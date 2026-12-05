package com.vanlyn.modeling;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.OutputStream;

public class MainActivity extends Activity {
    private static final int REQ_SAVE = 1001;
    private static final int REQ_OPEN = 1002;

    private WebView web;
    private byte[] pendingData;
    private String pendingName;
    private ValueCallback<Uri[]> fileCb;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "VanlynAndroid");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, REQ_OPEN);
                } catch (Exception e) {
                    fileCb = null;
                    cb.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    // ---- JS bridge: window.VanlynAndroid.saveFileMime(name, dataUrl, mime) ----
    private class Bridge {
        @JavascriptInterface
        public void saveFileMime(final String name, final String dataUrl, final String mime) {
            try {
                int comma = dataUrl.indexOf(',');
                String meta = dataUrl.substring(0, comma);
                String body = dataUrl.substring(comma + 1);
                final byte[] data = meta.contains(";base64")
                        ? Base64.decode(body, Base64.DEFAULT)
                        : Uri.decode(body).getBytes("UTF-8");
                runOnUiThread(() -> startSave(name, mime, data));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Save failed: " + e.getMessage()));
            }
        }

        @JavascriptInterface
        public void saveFile(String name, String dataUrl) {
            saveFileMime(name, dataUrl, "application/octet-stream");
        }
    }

    private void startSave(String name, String mime, byte[] data) {
        pendingData = data;
        pendingName = (name == null || name.isEmpty()) ? "Vanlyn3D-file" : name;
        // keep the exact file name/extension: only .json gets its own type
        String type = pendingName.toLowerCase().endsWith(".json")
                ? "application/json" : "application/octet-stream";
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(type);
            i.putExtra(Intent.EXTRA_TITLE, pendingName);
            startActivityForResult(i, REQ_SAVE);
        } catch (Exception e) {
            pendingData = null;
            toast("Cannot open file picker: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SAVE) {
            byte[] bytes = pendingData;
            String name = pendingName;
            pendingData = null;
            if (res != RESULT_OK || data == null || data.getData() == null || bytes == null) {
                toast("Save cancelled");
                return;
            }
            try (OutputStream os = getContentResolver().openOutputStream(data.getData(), "wt")) {
                if (os == null) throw new Exception("no output stream");
                os.write(bytes);
                os.flush();
                toast("Saved: " + name);
            } catch (Exception e) {
                toast("Save failed: " + e.getMessage());
            }
        } else if (req == REQ_OPEN) {
            if (fileCb != null) {
                Uri[] r = null;
                if (res == RESULT_OK && data != null && data.getData() != null) {
                    r = new Uri[]{data.getData()};
                }
                fileCb.onReceiveValue(r);
                fileCb = null;
            }
        }
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
