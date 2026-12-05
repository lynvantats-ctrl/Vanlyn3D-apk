package com.vanlyn.modeling;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.*;
import java.io.*;

public class MainActivity extends Activity {
  WebView wv; ValueCallback<Uri[]> chooser;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    wv = new WebView(this); setContentView(wv);
    WebSettings s = wv.getSettings();
    s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(true);
    wv.addJavascriptInterface(new Object() {
      @JavascriptInterface public void saveFileMime(String name, String dataUrl, String mime) { save(name, dataUrl, mime); }
    }, "VanlynAndroid");
    wv.setWebViewClient(new WebViewClient());
    wv.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (chooser != null) chooser.onReceiveValue(null);
        chooser = cb;
        try { startActivityForResult(p.createIntent(), 1); } catch (Exception e) { chooser = null; return false; }
        return true;
      }
    });
    wv.loadUrl("file:///android_asset/index.html");
  }

  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req == 1 && chooser != null) { chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d)); chooser = null; }
  }

  void save(String name, String dataUrl, String mime) {
    try {
      byte[] data = Base64.decode(dataUrl.substring(dataUrl.indexOf(',') + 1), Base64.DEFAULT);
      OutputStream os; 
      if (Build.VERSION.SDK_INT >= 29) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, name); v.put(MediaStore.Downloads.MIME_TYPE, mime);
        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        os = getContentResolver().openOutputStream(getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v));
      } else {
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS); dir.mkdirs();
        os = new FileOutputStream(new File(dir, name));
      }
      os.write(data); os.close();
      runOnUiThread(() -> android.widget.Toast.makeText(this, "Saved " + name + " to Downloads", android.widget.Toast.LENGTH_LONG).show());
    } catch (Exception e) {
      runOnUiThread(() -> android.widget.Toast.makeText(this, "Save failed: " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show());
    }
  }

  @Override public void onBackPressed() { if (wv.canGoBack()) wv.goBack(); else super.onBackPressed(); }
}
