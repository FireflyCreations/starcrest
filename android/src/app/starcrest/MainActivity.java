package app.starcrest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Hosts the live game page. Its service worker keeps it offline-ready and updates it, exactly as in a browser.
 * If the page can't be reached (first launch with no internet), the copy inside the app is served at the
 * same address, so saves and achievements are shared between the two.
 */
public class MainActivity extends Activity {
  static final String HOST = "fireflycreations.github.io", ROOT = "/starcrest/", HOME = "https://" + HOST + ROOT;
  WebView web;
  /** True once the live page failed to load: from then on, files come from inside the app. */
  volatile boolean bundled;
  boolean loaded;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    web.setBackgroundColor(0xFF0E2448);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setTextZoom(100);
    web.setWebChromeClient(new WebChromeClient());
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return bundled ? asset(r.getUrl()) : null; }
      @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) { if (r.isForMainFrame()) fallBack(); }
      @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) { if (r.isForMainFrame()) fallBack(); }
      @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
        if (url.startsWith(HOME)) return false;
        if (loaded) browse(url);
        else fallBack(); // a Wi-Fi sign-in page got in the way
        return true;
      }
      @Override public void onPageFinished(WebView v, String url) {
        loaded = true;
        // WebView has no share sheet of its own
        v.evaluateJavascript("if(!navigator.share)navigator.share=function(d){Native.share([d.text,d.url].filter(Boolean).join('\\n'));return Promise.resolve()}", null);
      }
    });
    web.addJavascriptInterface(new Bridge(), "Native");
    setContentView(web);
    web.loadUrl(HOME);
  }

  void fallBack() {
    if (bundled) return;
    bundled = true;
    web.post(new Runnable() { @Override public void run() { if (web != null) web.loadUrl(HOME); } });
  }

  /** A file from inside the app, or null to let the request go to the internet. */
  WebResourceResponse asset(Uri u) {
    String p = u.getPath();
    if (!HOST.equals(u.getHost()) || p == null || !p.startsWith(ROOT) || p.contains("..")) return null;
    p = p.substring(ROOT.length());
    if (p.isEmpty()) p = "index.html";
    String t = p.endsWith(".html") ? "text/html" : p.endsWith(".css") ? "text/css" : p.endsWith(".woff2") ? "font/woff2" : p.endsWith(".png") ? "image/png" : p.endsWith(".webmanifest") ? "application/manifest+json" : null;
    if (t == null) return null;
    try { return new WebResourceResponse(t, t.startsWith("text/") ? "utf-8" : null, getAssets().open(p)); }
    catch (IOException e) {
      WebResourceResponse r = new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
      r.setStatusCodeAndReasonPhrase(404, "Not found");
      return r;
    }
  }

  void browse(String url) {
    if (!url.startsWith("https://")) return;
    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { /* no browser */ }
  }

  // ---- app updates (Updater does the work)
  final Runnable offer = new Runnable() { @Override public void run() { offerUpdate(); } };
  boolean asked, granting;
  AlertDialog box;

  void updateChanged() { runOnUiThread(offer); }

  /** Says a new version has been downloaded. Once per launch, unless the player checks by hand. */
  void offerUpdate() {
    if (asked || isFinishing() || Updater.screen != this || !Updater.state.equals("ready") || (box != null && box.isShowing())) return;
    asked = true;
    box = new AlertDialog.Builder(this).setTitle("Starcrest " + Updater.next + " is ready")
      .setMessage((Updater.notes.isEmpty() ? "" : Updater.notes + "\n\n") + "Your game is saved. The app closes to update."
        + (Updater.allowed(this) ? "" : " Android will first ask you to allow installs from Starcrest."))
      .setNegativeButton("Later", null)
      .setPositiveButton("Update", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
        if (Updater.allowed(MainActivity.this)) Updater.install(getApplicationContext());
        else { granting = true; Updater.askPermission(MainActivity.this); }
      }}).show();
  }

  /** Once installs are allowed, updates go in by themselves after you leave the app. */
  final Runnable updateWhenAway = new Runnable() { @Override public void run() {
    if (Updater.screen == null && web != null && !granting && Updater.state.equals("ready")) Updater.install(getApplicationContext());
  }};

  @Override protected void onStart() {
    super.onStart();
    web.removeCallbacks(updateWhenAway);
    Updater.screen = this;
    if (Updater.state.equals("installing") && !Updater.busy) Updater.state = "ready"; // Android asked and the answer was no
    if (granting) {
      granting = false;
      if (Updater.allowed(this)) Updater.install(getApplicationContext());
    } else offerUpdate();
    Updater.check(getApplicationContext(), false);
  }

  @Override protected void onStop() {
    super.onStop();
    Updater.screen = null;
    web.postDelayed(updateWhenAway, 5000);
  }

  class Bridge {
    @JavascriptInterface public String update() { return Updater.info(MainActivity.this); }
    @JavascriptInterface public void checkUpdate() { asked = false; Updater.check(getApplicationContext(), true); }
    @JavascriptInterface public void share(final String text) {
      runOnUiThread(new Runnable() { @Override public void run() {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null));
      }});
    }
  }

  /** Back closes an open sheet; with none open it leaves the game running in the background. */
  @Override public void onBackPressed() {
    web.evaluateJavascript("(function(){var s=document.getElementById('sheet-bg');if(!s||s.hidden||s.dataset.lock)return false;dispatchEvent(new KeyboardEvent('keydown',{key:'Escape'}));return true})()", new ValueCallback<String>() {
      @Override public void onReceiveValue(String v) { if (!"true".equals(v)) moveTaskToBack(true); }
    });
  }

  @Override protected void onPause() { super.onPause(); web.onPause(); }
  @Override protected void onResume() { super.onResume(); web.onResume(); }

  @Override protected void onDestroy() {
    if (box != null) box.dismiss();
    WebView w = web;
    web = null;
    w.destroy();
    super.onDestroy();
  }
}
