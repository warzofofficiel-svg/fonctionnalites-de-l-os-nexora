package com.nexora.os;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.speech.tts.*;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Écran d'accueil Nexora OS : l'interface web locale, reliée au vrai téléphone. */
public class Main extends Activity {
  static final String BASE = "https://nexora.local/";
  WebView web; SpeechRecognizer sr; TextToSpeech tts; boolean ttsOk; final Handler ui = new Handler(Looper.getMainLooper());
  PermissionRequest pending; ValueCallback<Uri[]> chooser; boolean wantMic; BroadcastReceiver pkgs;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this); web.setBackgroundColor(Color.BLACK); setContentView(web);
    WebSettings s = web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(false); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setTextZoom(100);
    web.setOverScrollMode(View.OVER_SCROLL_NEVER);
    web.addJavascriptInterface(new Bridge(), "NX");
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return r.getUrl().toString().startsWith(BASE) ? serve(r.getUrl().getPath()) : null; }
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { if (r.getUrl().toString().startsWith(BASE)) return false; go(new Intent(Intent.ACTION_VIEW, r.getUrl())); return true; }
      public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public void onPermissionRequest(final PermissionRequest q) {
        if (!q.getOrigin().toString().startsWith("https://nexora.local")) { q.deny(); return; }
        List<String> need = new ArrayList<String>();
        for (String r : q.getResources()) {
          if (r.equals(PermissionRequest.RESOURCE_VIDEO_CAPTURE) && !has(Manifest.permission.CAMERA)) need.add(Manifest.permission.CAMERA);
          if (r.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE) && !has(Manifest.permission.RECORD_AUDIO)) need.add(Manifest.permission.RECORD_AUDIO);
        }
        if (need.isEmpty()) q.grant(q.getResources()); else { pending = q; requestPermissions(need.toArray(new String[0]), 1); }
      }
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (chooser != null) chooser.onReceiveValue(null); chooser = cb;
        try { startActivityForResult(p.createIntent(), 3); } catch (Exception e) { chooser = null; return false; } return true;
      }
    });
    pkgs = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { js("window.__apps&&__apps()"); } };
    IntentFilter f = new IntentFilter(); f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addDataScheme("package"); registerReceiver(pkgs, f);
    immersive(); web.loadUrl(BASE + "index.html");
  }
  boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
  void immersive() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); }
  void js(final String s) { ui.post(new Runnable() { public void run() { if (web != null) web.evaluateJavascript(s, null); } }); }
  void go(Intent i) { try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); } catch (Exception e) { js("toast('Action non disponible sur ce téléphone')"); } }
  void sr(String k, String t) { js("window.__sr&&__sr(" + JSONObject.quote(k) + "," + JSONObject.quote(t) + ")"); }

  WebResourceResponse serve(String path) {
    try {
      if (path.startsWith("/icon/")) return new WebResourceResponse("image/png", null, new ByteArrayInputStream(icon(path.substring(6))));
      String m = path.endsWith(".js") ? "text/javascript" : path.endsWith(".css") ? "text/css" : path.endsWith(".woff2") ? "font/woff2" : "text/html";
      return new WebResourceResponse(m, m.startsWith("text") ? "utf-8" : null, getAssets().open(path.substring(1)));
    } catch (Exception e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0])); }
  }
  byte[] icon(String p) throws Exception {
    Drawable d = getPackageManager().getApplicationIcon(p); Bitmap b = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); d.setBounds(0, 0, 144, 144); d.draw(c);
    ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.PNG, 100, o); return o.toByteArray();
  }

  void listenNow() {
    if (!has(Manifest.permission.RECORD_AUDIO)) { wantMic = true; requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2); return; }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) { sr("error", "service-not-allowed"); sr("end", ""); return; }
    if (sr == null) { sr = SpeechRecognizer.createSpeechRecognizer(this); sr.setRecognitionListener(new RecognitionListener() {
      public void onReadyForSpeech(Bundle b) { sr("start", ""); } public void onBeginningOfSpeech() {} public void onRmsChanged(float v) {} public void onBufferReceived(byte[] b) {} public void onEndOfSpeech() {} public void onEvent(int t, Bundle b) {}
      public void onError(int e) { if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) sr("error", "not-allowed"); sr("end", ""); }
      public void onResults(Bundle b) { send("final", b); sr("end", ""); } public void onPartialResults(Bundle b) { send("partial", b); }
      void send(String k, Bundle b) { ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if (l != null && !l.isEmpty() && l.get(0).length() > 0) sr(k, l.get(0)); }
    }); }
    Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR"); i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true); i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
    sr.startListening(i);
  }
  void sayNow(String t) { Bundle p = new Bundle(); tts.speak(t, TextToSpeech.QUEUE_FLUSH, p, "n"); }

  class Bridge {
    @JavascriptInterface public String apps() {
      JSONArray a = new JSONArray(); PackageManager pm = getPackageManager(); Set<String> seen = new HashSet<String>();
      for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
        String p = r.activityInfo.packageName; if (p.equals(getPackageName()) || !seen.add(p)) continue;
        try { a.put(new JSONObject().put("p", p).put("n", r.loadLabel(pm).toString())); } catch (JSONException e) { }
      } return a.toString();
    }
    @JavascriptInterface public void launch(final String p) { ui.post(new Runnable() { public void run() { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) go(i); } }); }
    @JavascriptInterface public void dial(String n) { go(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", n, null))); }
    @JavascriptInterface public void web(String q) { go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))); }
    @JavascriptInterface public void settings() { go(new Intent(Settings.ACTION_SETTINGS)); }
    @JavascriptInterface public void torch(boolean on) { try { CameraManager m = (CameraManager) getSystemService(CAMERA_SERVICE); for (String id : m.getCameraIdList()) { Boolean f = m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE); if (f != null && f) { m.setTorchMode(id, on); break; } } } catch (Exception e) { } }
    @JavascriptInterface public void volume(double v) { try { AudioManager m = (AudioManager) getSystemService(AUDIO_SERVICE); m.setStreamVolume(AudioManager.STREAM_MUSIC, (int) Math.round(v * m.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0); } catch (Exception e) { } }
    @JavascriptInterface public void bright(final double v) { ui.post(new Runnable() { public void run() { WindowManager.LayoutParams p = getWindow().getAttributes(); p.screenBrightness = v >= .99 ? -1f : (float) Math.max(.02, v); getWindow().setAttributes(p); } }); }
    @JavascriptInterface public void listen() { ui.post(new Runnable() { public void run() { listenNow(); } }); }
    @JavascriptInterface public void unlisten() { ui.post(new Runnable() { public void run() { if (sr != null) sr.cancel(); sr("end", ""); } }); }
    @JavascriptInterface public void speak(final String t) { ui.post(new Runnable() { public void run() {
      if (tts != null) { if (ttsOk) sayNow(t); else js("__said()"); return; }
      tts = new TextToSpeech(Main.this, new TextToSpeech.OnInitListener() { public void onInit(int s) { ttsOk = s == TextToSpeech.SUCCESS; if (!ttsOk) { js("__said()"); return; } tts.setLanguage(Locale.FRANCE);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() { public void onStart(String u) {} public void onDone(String u) { js("__said()"); } public void onError(String u) { js("__said()"); } }); sayNow(t); } });
    } }); }
    @JavascriptInterface public void hush() { ui.post(new Runnable() { public void run() { if (tts != null) tts.stop(); } }); }
    @JavascriptInterface public boolean save(String name, String b64) {
      if (Build.VERSION.SDK_INT < 29) return false;
      try { ContentValues v = new ContentValues(); v.put("_display_name", name); v.put("mime_type", "image/jpeg"); v.put("relative_path", "Pictures/Nexora"); Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v); OutputStream o = getContentResolver().openOutputStream(u); o.write(Base64.decode(b64, 0)); o.close(); return true; } catch (Exception e) { return false; }
    }
  }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) {
    if (c == 1 && pending != null) { boolean ok = g.length > 0; for (int x : g) ok &= x == 0; if (ok) pending.grant(pending.getResources()); else pending.deny(); pending = null; }
    if (c == 2 && wantMic) { wantMic = false; if (g.length > 0 && g[0] == 0) listenNow(); else { sr("error", "not-allowed"); sr("end", ""); } }
  }
  @Override protected void onActivityResult(int c, int r, Intent d) { if (c == 3 && chooser != null) { chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r, d)); chooser = null; } }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); js("window.__home&&__home()"); }
  @Override public void onBackPressed() { js("window.__back&&__back()"); }
  @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }
  @Override protected void onResume() { super.onResume(); web.onResume(); }
  @Override protected void onPause() { if (sr != null) sr.cancel(); web.onPause(); super.onPause(); }
  @Override protected void onDestroy() { unregisterReceiver(pkgs); if (sr != null) sr.destroy(); if (tts != null) tts.shutdown(); web.destroy(); web = null; super.onDestroy(); }
}
