package com.aurex.app; // samakan dengan nama paket proyek Anda

import android.Manifest;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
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
                Manifest.permission.RECORD_AUDIO,
                "android.permission.POST_NOTIFICATIONS"}, 1);

        // Alamat https://aurex.local/ dilayani dari assets, jadi muat ulang juga berhasil
        final Context app = getApplicationContext();
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void set(String json) { jadwal(app, json); }
        }, "AndroidAlarm");
        web.loadUrl("https://aurex.local/");
    }

    static synchronized void jadwal(Context c, String json) {
        SharedPreferences p = c.getSharedPreferences("ingat", 0);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        int flag = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        for (int i = 0; i < p.getInt("jumlah", 0); i++)
            am.cancel(PendingIntent.getBroadcast(c, i, new Intent(c, Ingat.class), flag));
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                long ms = o.getLong("ms");
                if (ms <= System.currentTimeMillis()) continue;
                PendingIntent pi = PendingIntent.getBroadcast(c, i,
                        new Intent(c, Ingat.class).putExtra("n", o.getString("n")), flag);
                if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
            }
            p.edit().putString("data", json).putInt("jumlah", a.length()).apply();
        } catch (JSONException e) {
            android.util.Log.e("Aurex", "jadwal", e);
        }
    }

    public static class Ingat extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent in) {
            if (in.getAction() != null) { // HP dinyalakan ulang atau aplikasi diperbarui
                jadwal(c, c.getSharedPreferences("ingat", 0).getString("data", "[]"));
                return;
            }
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel("agenda", "Pengingat agenda",
                        NotificationManager.IMPORTANCE_HIGH));
                b = new Notification.Builder(c, "agenda");
            } else b = new Notification.Builder(c).setDefaults(Notification.DEFAULT_ALL);
            String n = in.getStringExtra("n");
            nm.notify((int) System.currentTimeMillis(), b
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("Pengingat Aurex").setContentText(n).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 0,
                            new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                    .build());
        }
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
