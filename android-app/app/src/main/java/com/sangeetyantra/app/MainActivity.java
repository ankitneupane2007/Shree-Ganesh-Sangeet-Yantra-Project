package com.sangeetyantra.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    public static MainActivity activeInstance = null;
    private static final String APP_ORIGIN = "https://sangeetyantra.app";
    private static final int REQ_MEDIA_PERMS = 1001;

    private WebView webView;
    private FrameLayout rootLayout;
    private View customFullscreenView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private String initialNavView = null;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeInstance = this;
        stopService(new Intent(this, RadioWidgetService.class));

        if (getIntent() != null) {
            initialNavView = getIntent().getStringExtra("navigateView");
        }

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.parseColor("#0d1321"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0d1321"));
        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(rootLayout);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);

        webView.addJavascriptInterface(new NativeMediaBridge(), "_AndroidMediaBridge");
        webView.addJavascriptInterface(new NativeWidgetBridge(), "_AndroidWidgetBridge");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customFullscreenView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customFullscreenView = view;
                customViewCallback = callback;
                rootLayout.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                webView.setVisibility(View.GONE);
            }

            @Override
            public void onHideCustomView() {
                if (customFullscreenView == null) return;
                webView.setVisibility(View.VISIBLE);
                rootLayout.removeView(customFullscreenView);
                customFullscreenView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && "sangeetyantra.app".equalsIgnoreCase(uri.getHost())) {
                    String path = uri.getPath();
                    if (path == null || path.equals("/") || path.equals("/index.html")) {
                        try {
                            InputStream is = getAssets().open("www/index.html");
                            return new WebResourceResponse("text/html", "UTF-8", is);
                        } catch (Exception ignored) {}
                    }
                    if (path != null && path.startsWith("/device-media/")) {
                        return serveDeviceMedia(path, request.getRequestHeaders());
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                String host = uri.getHost();
                if ("sangeetyantra.app".equalsIgnoreCase(host)) {
                    return false;
                }
                if (request.isForMainFrame()) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                        return true;
                    } catch (Exception ignored) {}
                }
                return false;
            }
        });

        webView.loadUrl(APP_ORIGIN + "/index.html");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null) {
            String nav = intent.getStringExtra("navigateView");
            if (nav != null && !nav.isEmpty()) {
                dispatchWidgetCmd("navigate", nav);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activeInstance = this;
        stopService(new Intent(this, RadioWidgetService.class));
    }

    @Override
    protected void onDestroy() {
        if (activeInstance == this) activeInstance = null;
        super.onDestroy();
    }

    public void dispatchWidgetCmd(String cmd, String arg) {
        if (webView == null) return;
        runOnUiThread(() -> webView.evaluateJavascript(
                "if(window._handleNativeWidgetCommand) window._handleNativeWidgetCommand("
                        + JSONObject.quote(cmd) + "," + JSONObject.quote(arg != null ? arg : "") + ");", null));
    }

    private WebResourceResponse serveDeviceMedia(String path, Map<String, String> reqHeaders) {
        try {
            String[] parts = path.split("/");
            if (parts.length < 4) return null;
            String kind = parts[2];
            long id = Long.parseLong(parts[3]);
            Uri baseUri = "video".equals(kind)
                    ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            Uri itemUri = ContentUris.withAppendedId(baseUri, id);
            ContentResolver cr = getContentResolver();
            String mime = cr.getType(itemUri);
            if (mime == null) mime = "video".equals(kind) ? "video/mp4" : "audio/mpeg";

            AssetFileDescriptor afd = cr.openAssetFileDescriptor(itemUri, "r");
            if (afd == null) return null;
            long totalLen = afd.getLength();
            InputStream is = afd.createInputStream();

            String rangeHeader = reqHeaders != null ? reqHeaders.get("Range") : null;
            if (rangeHeader != null && rangeHeader.startsWith("bytes=") && totalLen > 0) {
                String[] rangeParts = rangeHeader.substring(6).split("-");
                long start = Long.parseLong(rangeParts[0]);
                long end = (rangeParts.length > 1 && !rangeParts[1].isEmpty())
                        ? Long.parseLong(rangeParts[1]) : totalLen - 1;
                if (end >= totalLen) end = totalLen - 1;
                long skipped = is.skip(start);
                if (skipped < start) {
                    byte[] buf = new byte[4096];
                    long rem = start - skipped;
                    while (rem > 0) {
                        int r = is.read(buf, 0, (int) Math.min(buf.length, rem));
                        if (r <= 0) break;
                        rem -= r;
                    }
                }
                Map<String, String> headers = new HashMap<>();
                headers.put("Accept-Ranges", "bytes");
                headers.put("Content-Range", "bytes " + start + "-" + end + "/" + totalLen);
                headers.put("Content-Length", String.valueOf(end - start + 1));
                return new WebResourceResponse(mime, "binary", 206, "Partial Content", headers, is);
            }

            Map<String, String> headers = new HashMap<>();
            headers.put("Accept-Ranges", "bytes");
            if (totalLen > 0) headers.put("Content-Length", String.valueOf(totalLen));
            return new WebResourceResponse(mime, "binary", 200, "OK", headers, is);
        } catch (Exception e) {
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                    new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        }
    }

    private String[] getRequiredMediaPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{ Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO };
        }
        return new String[]{ Manifest.permission.READ_EXTERNAL_STORAGE };
    }

    private boolean hasMediaPermissions() {
        for (String p : getRequiredMediaPermissions()) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    private void queryAndSendDeviceMedia() {
        new Thread(() -> {
            JSONObject result = new JSONObject();
            JSONArray audios = new JSONArray();
            JSONArray videos = new JSONArray();
            ContentResolver cr = getContentResolver();
            try {
                String[] audioCols = {
                        MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.SIZE,
                        MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DATE_ADDED
                };
                try (Cursor c = cr.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        audioCols, MediaStore.Audio.Media.IS_MUSIC + "!=0", null,
                        MediaStore.Audio.Media.DATE_ADDED + " DESC")) {
                    if (c != null) {
                        while (c.moveToNext()) {
                            long id = c.getLong(0);
                            String title = c.getString(1);
                            String disp = c.getString(2);
                            JSONObject o = new JSONObject();
                            o.put("id", "and-a-" + id);
                            o.put("name", (title != null && !title.isEmpty()) ? title : disp);
                            o.put("fileName", disp);
                            o.put("size", c.getLong(3));
                            o.put("mime", c.getString(4) != null ? c.getString(4) : "audio/mpeg");
                            o.put("kind", "audio");
                            o.put("addedAt", c.getLong(5) * 1000L);
                            o.put("url", APP_ORIGIN + "/device-media/audio/" + id);
                            audios.put(o);
                        }
                    }
                }
                String[] videoCols = {
                        MediaStore.Video.Media._ID, MediaStore.Video.Media.TITLE,
                        MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE,
                        MediaStore.Video.Media.MIME_TYPE, MediaStore.Video.Media.DATE_ADDED
                };
                try (Cursor c = cr.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        videoCols, null, null, MediaStore.Video.Media.DATE_ADDED + " DESC")) {
                    if (c != null) {
                        while (c.moveToNext()) {
                            long id = c.getLong(0);
                            String title = c.getString(1);
                            String disp = c.getString(2);
                            JSONObject o = new JSONObject();
                            o.put("id", "and-v-" + id);
                            o.put("name", (title != null && !title.isEmpty()) ? title : disp);
                            o.put("fileName", disp);
                            o.put("size", c.getLong(3));
                            o.put("mime", c.getString(4) != null ? c.getString(4) : "video/mp4");
                            o.put("kind", "video");
                            o.put("addedAt", c.getLong(5) * 1000L);
                            o.put("url", APP_ORIGIN + "/device-media/video/" + id);
                            videos.put(o);
                        }
                    }
                }
                result.put("audio", audios);
                result.put("video", videos);
            } catch (Exception ignored) {}
            final String jsonStr = JSONObject.quote(result.toString());
            runOnUiThread(() -> webView.evaluateJavascript(
                    "if(window._onAndroidMediaResult) window._onAndroidMediaResult(" + jsonStr + ");", null));
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERMS) {
            if (hasMediaPermissions()) queryAndSendDeviceMedia();
            else runOnUiThread(() -> webView.evaluateJavascript(
                    "if(window._onAndroidMediaResult) window._onAndroidMediaResult('{\"audio\":[],\"video\":[]}');", null));
        }
    }

    @Override
    public void onBackPressed() {
        if (customFullscreenView != null && webView.getWebChromeClient() != null) {
            webView.getWebChromeClient().onHideCustomView();
            return;
        }
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    public class NativeMediaBridge {
        @JavascriptInterface
        public void scanMedia(boolean silent) {
            if (hasMediaPermissions()) queryAndSendDeviceMedia();
            else if (!silent) runOnUiThread(() -> requestPermissions(getRequiredMediaPermissions(), REQ_MEDIA_PERMS));
            else runOnUiThread(() -> webView.evaluateJavascript(
                    "if(window._onAndroidMediaResult) window._onAndroidMediaResult('{\"audio\":[],\"video\":[]}');", null));
        }
    }

    public class NativeWidgetBridge {
        @JavascriptInterface
        public void syncState(String json) {
            WidgetHelper.saveFromJson(MainActivity.this, json);
        }

        @JavascriptInterface
        public boolean pinWidget(String kind) {
            return WidgetHelper.pinWidget(MainActivity.this, kind);
        }

        @JavascriptInterface
        public String consumePendingState() {
            try {
                SharedPreferences p = WidgetHelper.prefs(MainActivity.this);
                JSONObject res = new JSONObject();
                if (initialNavView != null && !initialNavView.isEmpty()) {
                    res.put("navigate", initialNavView);
                    initialNavView = null;
                }
                String pAlarm = p.getString("pendingAlarmId", "");
                if (!pAlarm.isEmpty()) {
                    res.put("alarmToggledId", pAlarm);
                    res.put("alarmEnabled", p.getBoolean("pendingAlarmVal", true));
                    p.edit().remove("pendingAlarmId").remove("pendingAlarmVal").apply();
                }
                return res.toString();
            } catch (Exception e) {
                return "{}";
            }
        }
    }
}
