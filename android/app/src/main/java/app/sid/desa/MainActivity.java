package app.sid.desa;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

/**
 * Cangkang aplikasi: menampilkan web app Apps Script (/exec) di dalam iframe,
 * sehingga spanduk "Aplikasi ini dibuat oleh pengguna Google Apps Script" tidak tampil.
 * Semua tautan /exec lain juga dibuka dengan cara yang sama.
 */
public class MainActivity extends Activity {
    static final int REQ_FILE = 1, REQ_PERM = 2, REQ_GEO = 3, REQ_NOTIF = 4;
    static final String BASE = "https://sid.app/";

    WebView web;
    boolean wrapperMode;
    ValueCallback<Uri[]> fileCb;
    PermissionRequest pendingReq;
    GeolocationPermissions.Callback geoCb;
    String geoOrigin;

    // ---------- helper tautan ----------
    static boolean isExec(String u) {
        if (u == null) return false;
        try {
            Uri p = Uri.parse(u);
            return "script.google.com".equals(p.getHost()) && u.contains("/macros/");
        } catch (Exception e) {
            return false;
        }
    }

    static boolean isExternal(String u) {
        if (u == null) return false;
        String l = u.toLowerCase();
        return l.startsWith("tel:") || l.startsWith("mailto:") || l.startsWith("sms:") || l.startsWith("geo:")
                || l.startsWith("market:") || l.startsWith("intent:") || l.startsWith("whatsapp:")
                || l.startsWith("https://wa.me/") || l.startsWith("https://api.whatsapp.com/")
                || l.startsWith("https://maps.app.goo.gl/") || l.startsWith("https://www.google.com/maps")
                || l.startsWith("https://maps.google.com");
    }

    static boolean trusted(String origin) {
        if (origin == null) return false;
        try {
            String h = Uri.parse(origin).getHost();
            return h != null && (h.equals("sid.app") || h.equals("script.google.com") || h.endsWith(".googleusercontent.com"));
        } catch (Exception e) {
            return false;
        }
    }

    static String wrapper(String url) {
        String u = url.replace("&", "&amp;").replace("\"", "&quot;");
        return "<!doctype html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<style>html,body{margin:0;height:100%;background:#f4f6f4}"
                + "iframe{border:0;width:100%;height:100%;display:block}</style></head><body>"
                + "<iframe src=\"" + u + "\" allow=\"geolocation *; camera *; clipboard-write *; fullscreen *\" allowfullscreen></iframe>"
                + "</body></html>";
    }

    boolean has(String perm) {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    /** Mengembalikan true jika tautan sudah ditangani (dibuka di luar / Activity baru). */
    boolean handle(String url) {
        if (url == null || url.equals("about:blank")) return true;
        if (isExternal(url)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
            return true;
        }
        if (wrapperMode) {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("url", url);
            startActivity(i);
            return true;
        }
        return false;
    }

    // ---------- siklus hidup ----------
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(Color.parseColor(BuildConfig.THEME_COLOR));
        } catch (Exception ignored) {
        }
        String link = getIntent().getStringExtra("url");
        boolean linkMode = link != null && link.length() > 0;
        wrapperMode = !linkMode || isExec(link);

        web = new WebView(this);
        setContentView(web);
        setup(web, wrapperMode);

        if (!linkMode) {
            web.loadDataWithBaseURL(BASE, wrapper(BuildConfig.EXEC_URL), "text/html", "utf-8", null);
            Notif.channels(this);
            Notif.schedule(this);
            askNotifPerm();
            Notif.pollAsync(this);
        } else if (wrapperMode) {
            web.loadDataWithBaseURL(BASE, wrapper(link), "text/html", "utf-8", null);
        } else {
            web.loadUrl(link);
        }
    }

    @SuppressWarnings("SetJavaScriptEnabled")
    void setup(WebView w, boolean withBridge) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setAllowFileAccess(false);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, true);

        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                return handle(r.getUrl().toString());
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tmp = new WebView(MainActivity.this);
                tmp.setWebViewClient(new WebViewClient() {
                    boolean done = false;

                    void go(WebView v, String u) {
                        if (done || u == null || u.equals("about:blank")) return;
                        done = true;
                        if (!handle(u)) web.loadUrl(u);
                        v.stopLoading();
                        v.destroy();
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                        go(v, r.getUrl().toString());
                        return true;
                    }

                    @Override
                    public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) {
                        go(v, u);
                    }
                });
                WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
                t.setWebView(tmp);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(p.createIntent(), REQ_FILE);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        boolean wantsVideo = false;
                        for (String r : req.getResources()) {
                            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) wantsVideo = true;
                        }
                        if (!wantsVideo || !trusted(req.getOrigin().toString())) {
                            req.deny();
                            return;
                        }
                        if (has(Manifest.permission.CAMERA)) {
                            req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                        } else {
                            pendingReq = req;
                            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_PERM);
                        }
                    }
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(final String origin, final GeolocationPermissions.Callback cb) {
                if (!trusted(origin)) {
                    cb.invoke(origin, false, false);
                    return;
                }
                if (has(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    cb.invoke(origin, true, false);
                } else {
                    geoCb = cb;
                    geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_GEO);
                }
            }
        });

        w.setDownloadListener((url, ua, cd, mime, len) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });

        if (withBridge) w.addJavascriptInterface(new Bridge(), "AndroidApp");
    }

    @Override
    protected void onResume() {
        super.onResume();
        Notif.pollSoon(this);
    }

    void askNotifPerm() {
        if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS) && Notif.enabled(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        boolean ok = res.length > 0;
        for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
        if (code == REQ_PERM && pendingReq != null) {
            if (ok) pendingReq.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            else pendingReq.deny();
            pendingReq = null;
        }
        if (code == REQ_GEO && geoCb != null) {
            geoCb.invoke(geoOrigin, ok, false);
            geoCb = null;
        }
        if (code == REQ_NOTIF && ok) Notif.pollAsync(this);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    // ---------- jembatan ke halaman web (window.AndroidApp) ----------
    class Bridge {
        @JavascriptInterface
        public String info() {
            try {
                JSONObject o = new JSONObject();
                o.put("app", true);
                o.put("versionName", BuildConfig.VERSION_NAME);
                o.put("versionCode", BuildConfig.VERSION_CODE);
                o.put("repo", BuildConfig.GITHUB_REPO);
                o.put("notifOn", Notif.enabled(MainActivity.this));
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                boolean perm = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS);
                o.put("permOk", perm && nm.areNotificationsEnabled());
                o.put("lastOk", Notif.sp(MainActivity.this).getLong("last_ok", 0L));
                o.put("lastErr", Notif.sp(MainActivity.this).getString("last_err", ""));
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                o.put("batteryOk", pm != null && pm.isIgnoringBatteryOptimizations(getPackageName()));
                return o.toString();
            } catch (Exception e) {
                return "{\"app\":true}";
            }
        }

        @JavascriptInterface
        public void setNotif(boolean on) {
            Notif.setEnabled(MainActivity.this, on);
            if (on) runOnUiThread(new Runnable() {
                public void run() {
                    askNotifPerm();
                }
            });
        }

        @JavascriptInterface
        public void requestPermission() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                    } else {
                        try {
                            Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                            startActivity(i);
                        } catch (Exception ignored) {
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public void test() {
            Notif.channels(MainActivity.this);
            Notif.show(MainActivity.this, "test", "Uji notifikasi", "Notifikasi melayang berfungsi dengan baik.", "", true);
        }

        /** Minta HP tidak membatasi baterai untuk aplikasi ini agar pemeriksaan notifikasi di latar belakang tidak dihentikan. */
        @JavascriptInterface
        public void batteryHelp() {
            runOnUiThread(new Runnable() {
                public void run() {
                    Uri pkg = Uri.parse("package:" + getPackageName());
                    try {
                        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                            startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg));
                        } else {
                            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
                        }
                    } catch (Exception e) {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
                        } catch (Exception ignored) {
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public void pollNow() {
            Notif.pollAsync(MainActivity.this);
        }

        /** Membuka tautan (mis. unduhan APK terbaru) di peramban/pengunduh bawaan HP. */
        @JavascriptInterface
        public void openUrl(final String u) {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
                    } catch (Exception ignored) {
                    }
                }
            });
        }
    }
}
