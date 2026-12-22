package com.aurex.app; // samakan dengan nama paket proyek Anda

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> pilihFile;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if ("aurex.local".equals(r.getUrl().getHost())) {
                    try {
                        return new WebResourceResponse("text/html", "UTF-8", getAssets().open("index.html"));
                    } catch (java.io.IOException e) {
                        return null;
                    }
                }
                return null;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                boolean ok = punya(Manifest.permission.ACCESS_FINE_LOCATION)
                        || punya(Manifest.permission.ACCESS_COARSE_LOCATION);
                cb.invoke(origin, ok, false);
            }
            @Override
            public void onPermissionRequest(PermissionRequest r) {
                for (String x : r.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(x) && punya(Manifest.permission.RECORD_AUDIO)) {
                        r.grant(new String[]{x});
                        return;
                    }
                }
                r.deny();
            }
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pilihFile != null) pilihFile.onReceiveValue(null);
                pilihFile = cb;
                startActivityForResult(p.createIntent(), 2);
                return true;
            }
        });

        // Pop-up izin asli Android saat aplikasi dibuka
        requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.RECORD_AUDIO}, 1);

        // Alamat https://aurex.local/ dilayani dari assets, jadi muat ulang juga berhasil
        web.loadUrl("https://aurex.local/");
    }

    private boolean punya(String izin) {
        return checkSelfPermission(izin) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == 2 && pilihFile != null) {
            pilihFile.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            pilihFile = null;
        }
    }
}
