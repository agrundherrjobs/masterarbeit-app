package app.masterarbeit.radar;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import org.json.*;

public class MainActivity extends Activity {
    private static final String SEITE = "file:///android_asset/index.html";
    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Kern.planen(this);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowContentAccess(false);
        web.addJavascriptInterface(new Bruecke(), "Radar");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith(SEITE)) return false;
                if (u.startsWith("https://")) try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (ActivityNotFoundException e) { /* kein Browser */ }
                return true; // in der App selbst laeuft nur die mitgelieferte Seite
            }
        });
        setContentView(web);
        web.loadUrl(SEITE + "#" + ziel(getIntent()));
        if (Build.VERSION.SDK_INT >= 33 && !Kern.erlaubt(this)) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    private static String ziel(Intent i) {
        String z = i == null ? null : i.getStringExtra("ziel");
        return z != null && z.matches("[A-Za-z0-9_-]{1,120}") ? z : "heute";
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.hasExtra("ziel")) js("location.hash='" + ziel(i) + "'");
    }
    @Override protected void onResume() { super.onResume(); web.onResume(); js("window.radarFeed&&radarFeed()"); hole(); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
    @Override public void onRequestPermissionsResult(int a, String[] p, int[] g) { js("window.radarInfo&&radarInfo()"); hole(); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    private void js(String s) { web.evaluateJavascript(s, null); }
    private void hole() {
        final Context c = getApplicationContext();
        new Thread(() -> { Kern.pruefen(c); runOnUiThread(() -> { if (!isDestroyed()) js("window.radarFeed&&radarFeed()"); }); }).start();
    }

    /** Nur diese Aufrufe kennt die Seite. */
    private final class Bruecke {
        @JavascriptInterface public String getState() { return Kern.eigen(MainActivity.this); }
        @JavascriptInterface public boolean setState(String s) { return Logik.obj(s).optJSONObject("status") != null && Kern.schreib(MainActivity.this, "eigen.json", s); }
        @JavascriptInterface public String getFeed() { return Kern.liste(MainActivity.this); }
        @JavascriptInterface public String getInfo() {
            SharedPreferences p = Kern.prefs(MainActivity.this);
            try { return new JSONObject().put("allowed", Kern.erlaubt(MainActivity.this)).put("feed", !Kern.adresse(MainActivity.this).isEmpty()).put("last", p.getLong("last", 0)).put("error", p.getBoolean("fehler", false)).toString(); }
            catch (JSONException e) { return "{}"; }
        }
        @JavascriptInterface public void refresh() { hole(); }
        @JavascriptInterface public void test() { Kern.stell(MainActivity.this, System.currentTimeMillis() + 10_000, Kern.TAG_TEST); }
        @JavascriptInterface public void allow() {
            runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        }
    }
}
