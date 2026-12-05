package com.mexaclic.sample;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mexaclic.ads.AdListener;
import com.mexaclic.ads.MexaclicAds;
import com.mexaclic.ads.MexaclicBannerView;
import com.mexaclic.ads.MexaclicFullscreenAd;
import com.mexaclic.ads.MexaclicNativeAd;

import kotlin.Unit;

/** El mismo SDK desde Java: banner, recompensado y nativo. MexaclicAds.initialize ya se llamó en SampleApp. */
public class JavaExampleActivity extends Activity {
    private MexaclicBannerView banner;
    private MexaclicFullscreenAd rewarded;
    private TextView log;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(32, 96, 32, 32);
        setContentView(col);

        log = new TextView(this);
        log.setText("Eventos");
        col.addView(log);

        // Banner
        banner = new MexaclicBannerView(this);
        banner.setAdUnitId(MexaclicAds.TestIds.BANNER);
        banner.setListener(new AdListener() {
            @Override public void onAdLoaded() { say("Banner: cargado"); }
            @Override public void onAdFailed(String message) { say("Banner: error, " + message); }
        });
        col.addView(banner);
        banner.loadAd();

        // Recompensado
        rewarded = new MexaclicFullscreenAd(MexaclicAds.TestIds.REWARDED);
        rewarded.setListener(new AdListener() {
            @Override public void onReward(int amount, String name) { say("Recompensa: " + amount + " " + name); }
            @Override public void onAdClosed() { rewarded.load(); }
        });
        rewarded.load();
        Button show = new Button(this);
        show.setText("Ver anuncio y ganar monedas");
        show.setOnClickListener(v -> { if (!rewarded.show(this)) say("Todavía no está listo"); });
        col.addView(show);

        // Nativo
        TextView headline = new TextView(this);
        col.addView(headline);
        MexaclicNativeAd.Companion.load(MexaclicAds.TestIds.NATIVE, (ad, error) -> {
            if (ad == null) { headline.setText(error); return Unit.INSTANCE; }
            headline.setText(MexaclicNativeAd.LABEL + " · " + ad.getHeadline());
            ad.register(headline, headline, null);
            return Unit.INSTANCE;
        });
    }

    private void say(String s) { log.setText(s + "\n" + log.getText()); }

    @Override
    protected void onDestroy() { banner.destroy(); super.onDestroy(); }
}
