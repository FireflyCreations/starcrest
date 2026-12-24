package app.starcrest;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Keeps the app current: reads android/latest.json from the repo, downloads a newer Starcrest.apk, installs it.
 * This is for the Android app itself. The game inside it updates through its service worker (sw.js).
 * Android itself refuses any file that isn't signed with the same key as the installed app.
 */
class Updater {
  static final String BASE = "https://raw.githubusercontent.com/FireflyCreations/starcrest/main/";
  static final long EVERY = 60 * 60 * 1000L;
  /** Set while the app is on screen, so Android's own "Update?" box can be shown. */
  static volatile MainActivity screen;
  // idle, checking, current, downloading, ready, installing, failed, offline
  static volatile String state = "idle";
  static volatile String next = "", notes = "";
  static boolean busy;
  static long last;

  static PackageInfo mine(Context c) {
    try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }
    catch (PackageManager.NameNotFoundException e) { throw new RuntimeException(e); }
  }
  static File file(Context c) { return new File(c.getCacheDir(), "update.apk"); }

  /** "Install unknown apps" for Starcrest. The method is newer than the SDK this builds with. */
  static boolean allowed(Context c) {
    try { return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(c.getPackageManager()); }
    catch (Exception e) { return false; }
  }

  static String info(Context c) {
    try {
      return new JSONObject().put("v", mine(c).versionName).put("ok", allowed(c)).put("state", state).put("next", next).put("notes", notes).toString();
    } catch (JSONException e) { return "{}"; }
  }

  static void set(String s) {
    state = s;
    MainActivity a = screen;
    if (a != null) a.updateChanged();
  }

  static void check(final Context c, boolean now) {
    synchronized (Updater.class) {
      if (busy || (!now && last > 0 && System.currentTimeMillis() - last < EVERY)) return;
      busy = true;
    }
    new Thread(new Runnable() { @Override public void run() {
      try { look(c); last = System.currentTimeMillis(); }
      catch (IOException e) { set("offline"); }
      catch (Exception e) { set("failed"); }
      finally { synchronized (Updater.class) { busy = false; } }
    }}).start();
  }

  static void look(Context c) throws Exception {
    int have = mine(c).versionCode;
    File f = file(c);
    set("checking");
    JSONObject j = new JSONObject(new String(get(BASE + "android/latest.json", null), "UTF-8"));
    int code = j.getInt("code");
    if (code <= have) { f.delete(); set("current"); return; }
    next = j.getString("name");
    notes = j.optString("notes");
    if (!good(c, f, code, j.getString("sha256"))) {
      set("downloading");
      File part = new File(c.getCacheDir(), "update.part");
      get(BASE + "Starcrest.apk", part);
      f.delete();
      if (!part.renameTo(f) || !good(c, f, code, j.getString("sha256"))) { f.delete(); throw new Exception("bad download"); }
    }
    set("ready");
  }

  static boolean good(Context c, File f, int code, String sha) throws Exception {
    if (!f.exists()) return false;
    MessageDigest d = MessageDigest.getInstance("SHA-256");
    InputStream in = new FileInputStream(f);
    try { byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) d.update(b, 0, n); } finally { in.close(); }
    StringBuilder s = new StringBuilder();
    for (byte x : d.digest()) s.append(String.format("%02x", x & 255));
    if (!s.toString().equalsIgnoreCase(sha)) return false;
    PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
    return p != null && c.getPackageName().equals(p.packageName) && p.versionCode == code;
  }

  /** Reads an https address into a file, or into memory when there is no file. */
  static byte[] get(String url, File to) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    h.setConnectTimeout(15000);
    h.setReadTimeout(30000);
    h.setUseCaches(false);
    try {
      if (h.getResponseCode() != 200) throw new IOException("http " + h.getResponseCode());
      ByteArrayOutputStream mem = to == null ? new ByteArrayOutputStream() : null;
      OutputStream o = to == null ? mem : new FileOutputStream(to);
      try { copy(h.getInputStream(), o); } finally { o.close(); }
      return mem == null ? null : mem.toByteArray();
    } finally { h.disconnect(); }
  }

  static void copy(InputStream in, OutputStream o) throws IOException {
    try { byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); } finally { in.close(); }
  }

  /** Hands the download to Android. It closes the app, so only call this when nothing is in progress. */
  static void install(final Context c) {
    synchronized (Updater.class) {
      if (busy || !file(c).exists() || !allowed(c)) return;
      busy = true;
    }
    set("installing");
    new Thread(new Runnable() { @Override public void run() {
      try {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo s : pi.getMySessions()) { try { pi.abandonSession(s.getSessionId()); } catch (Exception e) { /* already gone */ } }
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        // Android 12 and up: an app may update itself without asking (2 = USER_ACTION_NOT_REQUIRED)
        if (Build.VERSION.SDK_INT >= 31) {
          try { p.getClass().getMethod("setRequireUserAction", int.class).invoke(p, 2); } catch (Exception e) { /* Android will ask */ }
        }
        int id = pi.createSession(p);
        PackageInstaller.Session s = pi.openSession(id);
        try {
          OutputStream o = s.openWrite("starcrest", 0, file(c).length());
          copy(new FileInputStream(file(c)), o);
          s.fsync(o);
          o.close();
          // Android fills in the result, so this one has to be mutable (0x02000000 = FLAG_MUTABLE)
          int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0);
          s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class), flags).getIntentSender());
        } finally { s.close(); }
      } catch (Exception e) { set("failed"); }
      finally { synchronized (Updater.class) { busy = false; } }
    }}).start();
  }

  static void askPermission(Activity a) {
    Uri me = Uri.parse("package:" + a.getPackageName());
    try { a.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", me)); }
    catch (Exception e) {
      try { a.startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", me)); } catch (Exception x) { /* no settings screen */ }
    }
  }

  /** What Android says after an install attempt. */
  public static class Result extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
      int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
      if (st == PackageInstaller.STATUS_SUCCESS) { file(c).delete(); return; }
      MainActivity a = screen;
      if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
        Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
        // off screen Android won't let us show the box, so the app offers it again next time it opens
        if (a != null && ask != null) { try { a.startActivity(ask); return; } catch (Exception e) { /* offered again below */ } }
        set("ready");
      } else set(st == PackageInstaller.STATUS_FAILURE_ABORTED ? "ready" : "failed");
    }
  }
}
