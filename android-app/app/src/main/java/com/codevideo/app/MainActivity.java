package com.codevideo.app;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String HOME_URL = "http://127.0.0.1:3000/";
    private static final int PICK_FILE = 4101;
    private static final int STORAGE_PERMISSION = 4102;
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private DownloadData pendingDownload;
    private boolean offlinePage;

    private static class DownloadData {
        final String url, agent, disposition, mime;
        DownloadData(String url, String agent, String disposition, String mime) {
            this.url = url; this.agent = agent; this.disposition = disposition; this.mime = mime;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(20, 18, 24));
        getWindow().setNavigationBarColor(Color.rgb(20, 18, 24));
        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(20, 18, 24));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        CookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return route(request.getUrl());
            }
            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return route(Uri.parse(url));
            }
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) showOfflinePage();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    picker.addCategory(Intent.CATEGORY_OPENABLE);
                    String[] accepted = params.getAcceptTypes();
                    List<String> types = new ArrayList<>();
                    if (accepted != null) {
                        for (String type : accepted) {
                            if (type != null && type.contains("/") && !"*/*".equals(type)
                                    && !types.contains(type)) types.add(type);
                        }
                    }
                    if (types.size() == 1) picker.setType(types.get(0));
                    else {
                        picker.setType("*/*");
                        if (!types.isEmpty()) picker.putExtra(Intent.EXTRA_MIME_TYPES,
                                types.toArray(new String[0]));
                    }
                    if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(Intent.createChooser(picker, "Chọn tệp"), PICK_FILE);
                    return true;
                } catch (ActivityNotFoundException error) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "Không tìm thấy trình chọn tệp",
                            Toast.LENGTH_LONG).show();
                    return false;
                }
            }
        });

        webView.setDownloadListener((url, agent, disposition, mime, length) ->
                startDownload(new DownloadData(url, agent, disposition, mime)));
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        webView.loadUrl(HOME_URL);
    }

    private boolean route(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme();
        if ("codevideo".equals(scheme)) {
            String action = uri.getHost();
            if ("retry".equals(action)) {
                offlinePage = false;
                webView.loadUrl(HOME_URL);
            } else if ("termux".equals(action)) openTermux();
            else if ("install-termux".equals(action)) {
                openExternal("https://f-droid.org/packages/com.termux/");
            }
            return true;
        }
        if ("http".equals(scheme) || "https".equals(scheme)) {
            String host = uri.getHost() == null ? "" : uri.getHost();
            if ("127.0.0.1".equals(host) || "localhost".equals(host)) return false;
            openExternal(uri.toString());
            return true;
        }
        return !"about".equals(scheme);
    }

    private void openTermux() {
        Intent intent = getPackageManager().getLaunchIntentForPackage("com.termux");
        if (intent != null) startActivity(intent);
        else openExternal("https://f-droid.org/packages/com.termux/");
    }

    private void openExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "Không mở được liên kết", Toast.LENGTH_SHORT).show();
        }
    }

    private void showOfflinePage() {
        if (isFinishing() || webView == null) return;
        offlinePage = true;
        String html = "<!doctype html><html lang='vi'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;background:#141218;color:#f4effa;font:16px system-ui;padding:24px;line-height:1.55}"
                + "h1{font-size:24px}.muted{color:#c8bfd2}.card{background:#211e27;border:1px solid #484052;"
                + "border-radius:16px;padding:16px;margin:16px 0}code{display:block;white-space:pre-wrap;"
                + "overflow-wrap:anywhere;background:#100e13;padding:12px;border-radius:10px;color:#d7c5ff}"
                + "a{display:block;text-align:center;text-decoration:none;color:#171321;background:#c7b7ff;"
                + "padding:13px;border-radius:12px;margin-top:12px;font-weight:700}.second{background:#383140;color:#fff}"
                + "</style></head><body><h1>Chưa kết nối được Code → Video</h1>"
                + "<p class='muted'>Cần chạy Node.js và FFmpeg trong Termux để xuất video.</p>"
                + "<div class='card'><b>1. Cài gói cần thiết</b>"
                + "<code>pkg update && pkg install nodejs ffmpeg git -y</code>"
                + "<b>2. Tải dự án và chạy máy chủ</b>"
                + "<code>git clone https://github.com/kiet13312/code-to-video.git<br>"
                + "cd code-to-video<br>node server.js</code>"
                + "<p class='muted'>Giữ Termux chạy, quay lại đây rồi nhấn Thử kết nối lại.</p></div>"
                + "<a href='codevideo://retry'>Thử kết nối lại</a>"
                + "<a class='second' href='codevideo://termux'>Mở Termux</a>"
                + "<a class='second' href='codevideo://install-termux'>Cài Termux</a></body></html>";
        webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null);
    }

    private void startDownload(DownloadData data) {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingDownload = data;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    STORAGE_PERMISSION);
            return;
        }
        enqueueDownload(data);
    }

    private void enqueueDownload(DownloadData data) {
        try {
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(data.url));
            String name = URLUtil.guessFileName(data.url, data.disposition, data.mime);
            request.setTitle(name);
            request.setDescription("Đang tải video Code → Video");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            if (data.mime != null) request.setMimeType(data.mime);
            if (data.agent != null) request.addRequestHeader("User-Agent", data.agent);
            String cookie = CookieManager.getInstance().getCookie(data.url);
            if (cookie != null) request.addRequestHeader("Cookie", cookie);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            manager.enqueue(request);
            Toast.makeText(this, "Đang tải: " + name, Toast.LENGTH_LONG).show();
        } catch (Exception error) {
            Toast.makeText(this, "Không tải được: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE && fileCallback != null) {
            Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == STORAGE_PERMISSION && pendingDownload != null) {
            DownloadData data = pendingDownload;
            pendingDownload = null;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                enqueueDownload(data);
            } else Toast.makeText(this, "Chưa được cấp quyền lưu tệp",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
            if (offlinePage) {
                offlinePage = false;
                webView.postDelayed(() -> {
                    if (webView != null) webView.loadUrl(HOME_URL);
                }, 600);
            }
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (fileCallback != null) {
            fileCallback.onReceiveValue(null);
            fileCallback = null;
        }
        if (webView != null) {
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
