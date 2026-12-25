package com.polemarxos.whatgoesaround;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.IOException;
import java.util.Collections;
import org.json.JSONObject;

/** Shows the game (the files of web/) in a WebView. The page has its own https address, but every file of it comes from inside the app. */
public class MainActivity extends Activity {
    static final String HOST = "appassets.androidplatform.net", HOME = "https://" + HOST + "/index.html";
    static final int INK = Color.rgb(0x06, 0x15, 0x3f);
    private WebView web;
    private FrameLayout root;
    private WifiManager.MulticastLock hear;   // without it some phones never pass broadcasts on to apps
    private final Net net = new Net(new Net.Out() {
        @Override public void msg(String c, String t) { js("NETIN(" + JSONObject.quote(c) + "," + JSONObject.quote(t) + ")"); }
        @Override public void state(String s) { js("NETST(" + JSONObject.quote(s) + ")"); }
    });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(INK);
        setContentView(root);
        // room for the clock at the top and the navigation bar at the bottom
        root.setOnApplyWindowInsetsListener((v, in) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = i.left; t = i.top; r = i.right; b = i.bottom;
            } else { l = in.getSystemWindowInsetLeft(); t = in.getSystemWindowInsetTop(); r = in.getSystemWindowInsetRight(); b = in.getSystemWindowInsetBottom(); }
            if (web != null) {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) web.getLayoutParams();
                p.setMargins(l, t, r, b);
                web.setLayoutParams(p);
            }
            return in;
        });
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        else root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::back);
        new Thread(() -> Updater.tidy(getApplicationContext())).start();
        open();
    }

    private void open() {
        web = new WebView(this);
        web.setBackgroundColor(INK);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHapticFeedbackEnabled(false);
        web.setOnLongClickListener(v -> true);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        s.setSupportZoom(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) {
                if (!HOST.equals(q.getUrl().getHost())) return null;
                String p = q.getUrl().getPath();
                p = p == null || p.length() < 2 ? "index.html" : p.substring(1);
                try { return new WebResourceResponse(mime(p), p.endsWith(".woff2") || p.endsWith(".webp") ? null : "utf-8", getAssets().open(p)); }
                catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", Collections.emptyMap(), new java.io.ByteArrayInputStream(new byte[0])); }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) { return !HOST.equals(q.getUrl().getHost()); }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {   // the system took the page's memory back: open it again
                if (v == web) { net.close(); room(false, false); root.removeView(v); v.destroy(); open(); root.requestApplyInsets(); }
                return true;
            }
        });
        web.addJavascriptInterface(new Droid(), "Droid");
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(HOME);
    }

    private void js(String code) { runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window.NETIN&&" + code.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029"), null); }); }

    /** while a room is open the screen stays on */
    private void room(boolean on, boolean lan) {
        runOnUiThread(() -> {
            if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            try {
                if (hear == null) { hear = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createMulticastLock("wga"); hear.setReferenceCounted(false); }
                if (lan) hear.acquire(); else hear.release();
            } catch (RuntimeException ignored) { }
        });
    }

    /** what the page may ask from the phone: its version, the self update and the game with other phones */
    private final class Droid {
        @JavascriptInterface public int code() { return (int) Updater.installed(MainActivity.this); }
        @JavascriptInterface public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public void update(String url) {
            Updater.start(getApplicationContext(), url, (state, n) -> runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window.UPDATED&&UPDATED('" + state + "'," + n + ")", null); }));
        }
        @JavascriptInterface public void netOnline(String will) { room(true, false); net.online("boardgamesagk.duckdns.org", 1884, will); }
        @JavascriptInterface public void netSub(String t) { net.sub(t); }
        @JavascriptInterface public void netUnsub(String t) { net.unsub(t); }
        @JavascriptInterface public void netPub(String t, String x, boolean keep) { net.pub(t, x, keep); }
        @JavascriptInterface public void lanHost(String info) { room(true, true); net.lanHost(info); }
        @JavascriptInterface public void lanInfo(String info) { net.lanInfo(info); }
        @JavascriptInterface public void lanFind() { room(true, true); net.lanFind(); }
        @JavascriptInterface public void lanJoin(String ip, int port) { room(true, true); net.lanJoin(ip, port); }
        @JavascriptInterface public void lanSend(String x) { net.lanSend(x); }
        @JavascriptInterface public void netClose() { net.close(); room(false, false); }
    }

    static String mime(String p) {
        if (p.endsWith(".html")) return "text/html";
        if (p.endsWith(".js")) return "text/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    private void back() { web.evaluateJavascript("window.BACKKEY?BACKKEY():false", r -> { if (!"true".equals(r)) moveTaskToBack(true); }); }
    @Override public void onBackPressed() { back(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { net.close(); root.removeAllViews(); web.destroy(); super.onDestroy(); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); root.requestApplyInsets(); }
}
