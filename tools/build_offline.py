"""Compila la app de ejemplo sin Gradle ni descargas: aapt2 + kotlinc + javac + d8 + apksigner.
Sirve para comprobar que la biblioteca y los ejemplos (Kotlin y Java) compilan cuando Gradle no puede usar el Android SDK.

Uso:  python tools/build_offline.py
Salida: dist/mexaclic-sample-debug.apk (firmado con una llave de depuración local).
Necesita el Android SDK (ANDROID_HOME), un JDK 17+ y el compilador de Kotlin en la caché de Gradle.
"""
import os, pathlib, re, shutil, subprocess, sys, zipfile

R = pathlib.Path(__file__).resolve().parent.parent
LIB = "mexaclic-ads"
SDK = pathlib.Path(os.environ.get("ANDROID_HOME", r"C:\Program Files (x86)\Android\android-sdk"))
BT = SDK / "build-tools" / "37.0.0"
JAR = SDK / "platforms" / "android-37.0" / "android.jar"
CACHE = pathlib.Path.home() / ".gradle/caches/modules-2/files-2.1"
JAVA = pathlib.Path(os.environ["JAVA_HOME"]) / "bin" if os.environ.get("JAVA_HOME") else pathlib.Path(shutil.which("java")).parent
EXE = ".exe" if os.name == "nt" else ""
MIN, TARGET, KT = "26", "37", "2.4.10"


def run(*a):
    r = subprocess.run([str(x) for x in a], capture_output=True, text=True, encoding="utf-8", errors="replace")
    out = (r.stdout + r.stderr).strip()
    if r.returncode:
        sys.exit(f"Falló {pathlib.Path(str(a[0])).name}:\n{out}")
    return out


def lib(group, name, ver):
    hit = list((CACHE / group / name / ver).glob(f"*/{name}-{ver}.jar"))
    if not hit:
        sys.exit(f"Falta {group}:{name}:{ver} en la caché de Gradle. Abre el proyecto en Android Studio y usa Gradle.")
    return hit[0]


K = "org.jetbrains.kotlin"
STD = lib(K, "kotlin-stdlib", KT)
KOTLINC = [STD, lib(K, "kotlin-compiler-embeddable", KT), lib(K, "kotlin-script-runtime", KT), lib(K, "kotlin-daemon-embeddable", KT),
           lib(K, "kotlin-reflect", "1.6.10"), lib("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.8.0"), lib("org.jetbrains", "annotations", "13.0")]


def manifest(mod, app_id, out):
    """Fusión mínima: agrega las actividades del SDK y los datos que Gradle pone por su cuenta."""
    m = (R / mod / "src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    sdk = (R / LIB / "src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    m = m.replace("</application>", re.search(r"<application>(.*)</application>", sdk, re.S).group(1) + "</application>")
    m = m.replace("<manifest ", f'<manifest package="{app_id}" android:versionCode="1" android:versionName="1.0.0" ', 1)
    m = m.replace("<application ", f'<uses-sdk android:minSdkVersion="{MIN}" android:targetSdkVersion="{TARGET}" /><application android:debuggable="true" ', 1)
    out.write_text(m, encoding="utf-8")


def build(mod):
    g = (R / mod / "build.gradle.kts").read_text(encoding="utf-8")
    ns, app_id = re.search(r'namespace = "([^"]+)"', g).group(1), re.search(r'applicationId = "([^"]+)"', g).group(1)
    o = R / "dist" / "obj" / mod
    shutil.rmtree(o, ignore_errors=True)
    for x in ("gen", "cls", "dex", "jcls"):
        (o / x).mkdir(parents=True)
    zips = []
    for i, res in enumerate([R / LIB / "src/main/res", R / mod / "src/main/res", R / mod / "src/debug/res"]):
        if res.is_dir():
            zips.append(o / f"res{i}.zip")
            run(BT / f"aapt2{EXE}", "compile", "--dir", res, "-o", zips[-1])
    manifest(mod, app_id, o / "AndroidManifest.xml")
    run(BT / f"aapt2{EXE}", "link", "-I", JAR, "--manifest", o / "AndroidManifest.xml", "--java", o / "gen", "--custom-package", ns, "--extra-packages", "com.mexaclic.ads.sdk",
        "--auto-add-overlay", "-o", o / "base.apk", *[a for i, z in enumerate(zips) for a in (("-R", z) if i else (z,))])
    run(JAVA / f"javac{EXE}", "-nowarn", "--release", "17", "-d", o / "jcls", *o.glob("gen/**/R.java"))
    src = [*R.glob(f"{LIB}/src/main/kotlin/**/*.kt"), *R.glob(f"{mod}/src/main/kotlin/**/*.kt")]
    java = [*R.glob(f"{mod}/src/main/java/**/*.java")]  # kotlinc lee los .java para resolver referencias cruzadas
    sep = os.pathsep
    warn = run(JAVA / f"java{EXE}", "-cp", sep.join(map(str, KOTLINC)), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-no-reflect", "-jvm-target", "17",
               "-cp", sep.join(map(str, [JAR, STD, o / "jcls"])), "-d", o / "cls", *src, *java)
    for l in warn.splitlines():
        if "warning:" in l and "sun.misc" not in l:
            print("  ", l.replace(str(R), "").strip())
    if java:  # los ejemplos en Java usan la biblioteca ya compilada
        run(JAVA / f"javac{EXE}", "-nowarn", "--release", "17", "-cp", sep.join(map(str, [JAR, STD, o / "jcls", o / "cls"])), "-d", o / "cls", *java)
    with zipfile.ZipFile(o / "all.jar", "w") as z:
        for d in ("cls", "jcls"):
            for f in (o / d).rglob("*.class"):
                z.write(f, f.relative_to(o / d).as_posix())
    run(JAVA / f"java{EXE}", "-cp", BT / "lib/d8.jar", "com.android.tools.r8.D8", "--debug", "--min-api", MIN, "--lib", JAR, "--output", o / "dex", o / "all.jar", STD)
    with zipfile.ZipFile(o / "base.apk", "a", zipfile.ZIP_DEFLATED) as z:
        for f in (o / "dex").glob("*.dex"):
            z.write(f, f.name)
    run(BT / f"zipalign{EXE}", "-f", "-p", "4", o / "base.apk", o / "aligned.apk")
    ks = R / "dist" / "debug.keystore"
    if not ks.exists():  # llave pública de depuración, como la de Android Studio; nunca sirve para publicar
        run(JAVA / f"keytool{EXE}", "-genkeypair", "-keystore", ks, "-storepass", "android", "-keypass", "android", "-alias", "androiddebugkey", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=Android Debug,O=Android,C=US")
    apk = R / "dist" / f"mexaclic-{mod}-debug.apk"
    signer = [JAVA / f"java{EXE}", "-jar", BT / "lib/apksigner.jar"]
    run(*signer, "sign", "--ks", ks, "--ks-pass", "pass:android", "--out", apk, o / "aligned.apk")
    run(*signer, "verify", "--min-sdk-version", MIN, apk)
    print(f"{apk.relative_to(R)}  {apk.stat().st_size / 1024:.0f} KB  {app_id}")


for m in sys.argv[1:] or ["sample"]:
    build(m)
