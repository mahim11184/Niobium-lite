package app.niobium.browser;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.view.Gravity;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.SslErrorHandler;
import android.net.http.SslError;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.widget.ImageView;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private FrameLayout root;
    private WebView browserUi;
    private WebView page;
    private boolean externalPage = false;
    private boolean overlayVisible = false;
    private boolean desktopSite = false;
    private String currentTitle = "New tab";
    private String defaultUserAgent;
    private View studioSplash;
    private boolean browserUiReady;
    private boolean loadingAnimationComplete;
    private boolean pageLoadFailed;

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CookieManager.getInstance().setAcceptCookie(true);
        defaultUserAgent = WebSettings.getDefaultUserAgent(this);
        buildBrowser();
        handleExternalIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExternalIntent(intent);
    }

    private void handleExternalIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return;
        Uri data = intent.getData();
        if (data == null) return;
        String scheme = data.getScheme();
        if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
            openPage(data.toString());
        }
    }

    private void buildBrowser() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        page = new WebView(this);
        configureWebView(page);
        page.setBackgroundColor(Color.WHITE);
        FrameLayout.LayoutParams pageParams = new FrameLayout.LayoutParams(-1, -1);
        pageParams.topMargin = dp(59); // The supplied HTML toolbar is 56px + its 2.5px progress line.
        root.addView(page, pageParams);
        page.setVisibility(View.GONE);

        browserUi = new WebView(this);
        configureWebView(browserUi);
        browserUi.setBackgroundColor(Color.TRANSPARENT);
        browserUi.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        browserUi.addJavascriptInterface(new BrowserBridge(), "Niobium");
        // Surface JavaScript failures from the browser UI instead of silently
        // leaving a visible toolbar with an empty, non-interactive viewport.
        browserUi.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(android.webkit.ConsoleMessage message) {
                if (message != null && message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                    String detail = message.message() == null ? "Unknown JavaScript error" : message.message();
                    android.util.Log.e("NiobiumUI", detail + " (line " + message.lineNumber() + ")");
                    runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        "Niobium UI error: " + detail, Toast.LENGTH_LONG).show());
                }
                return true;
            }
        });
        browserUi.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                browserUiReady = true;
                hideStudioSplashWhenReady();
            }
        });
        root.addView(browserUi, new FrameLayout.LayoutParams(-1, -1));
        // Keep the supplied HTML toolbar interactive while sending page-area gestures
        // through to the real Android WebView underneath its transparent viewport.
        browserUi.setOnTouchListener((view, event) -> {
            if (externalPage && !overlayVisible && event.getY() >= dp(59) && event.getY() < view.getHeight() - dp(48)) {
                MotionEvent forwarded = MotionEvent.obtain(event);
                forwarded.offsetLocation(0, -dp(59));
                page.dispatchTouchEvent(forwarded);
                forwarded.recycle();
                return true;
            }
            return false;
        });

        page.setDownloadListener((url, userAgent, disposition, mimeType, length) ->
            startDownload(url, userAgent, disposition, mimeType));
        page.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int progress) {
                browserUi.evaluateJavascript("if(window.setNativeLoadingProgress)setNativeLoadingProgress(" + progress + ")", null);
            }
            @Override public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty()) {
                    currentTitle = title;
                    String url = view.getUrl();
                    if (url != null) browserUi.evaluateJavascript("if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(title) + ")", null);
                }
            }
        });
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                externalPage = true;
                pageLoadFailed = false;
                overlayVisible = false;
                browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError();if(window.setNativeLoadingProgress)setNativeLoadingProgress(5);if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
            }
            @Override public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                browserUi.evaluateJavascript("if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
                if (!pageLoadFailed) {
                    overlayVisible = false;
                    browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError();if(window.setNativeLoadingProgress)setNativeLoadingProgress(100)", null);
                }
                notifyPageChanged(url);
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    String message = error == null ? "Network connection failed" : error.getDescription().toString();
                    showNativePageError(request.getUrl() == null ? view.getUrl() : request.getUrl().toString(), message);
                }
            }
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, android.webkit.WebResourceResponse response) {
                if (request != null && request.isForMainFrame() && response != null && response.getStatusCode() >= 400) {
                    showNativePageError(request.getUrl() == null ? view.getUrl() : request.getUrl().toString(),
                        "HTTP " + response.getStatusCode() + " " + response.getReasonPhrase());
                }
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showNativePageError(view.getUrl(), "SSL connection error");
            }
        });

        setContentView(root);
        browserUi.loadUrl("file:///android_asset/index.html");
        showStudioSplash();
    }



    private void showStudioSplash() {
        NiobiumLoadingView splash = new NiobiumLoadingView(this);
        splash.setLoadingDuration(1600L);
        splash.setOnLoadingCompleteListener(() -> {
            loadingAnimationComplete = true;
            hideStudioSplashWhenReady();
        });
        studioSplash = splash;
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
    }

    private void hideStudioSplashWhenReady() {
        if (!browserUiReady || !loadingAnimationComplete || studioSplash == null || isFinishing() || isDestroyed()) return;
        View splash = studioSplash;
        studioSplash = null;
        ObjectAnimator fade = ObjectAnimator.ofFloat(splash, View.ALPHA, 1f, 0f);
        fade.setDuration(260);
        fade.setInterpolator(new DecelerateInterpolator());
        fade.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (root != null) root.removeView(splash);
            }
        });
        fade.start();
    }

    private void showNativePageError(String url, String message) {
        pageLoadFailed = true;
        overlayVisible = true;
        String safeUrl = url == null ? "" : url;
        String safeMessage = message == null ? "Network connection failed" : message;
        browserUi.post(() -> browserUi.evaluateJavascript(
            "if(window.showOfflineError)showOfflineError(" + JSONObject.quote(safeUrl) + "," + JSONObject.quote(safeMessage) + ")",
            null));
    }

    private void configureWebView(WebView webView) {
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setDatabaseEnabled(true);
        webView.getSettings().setAllowFileAccess(true);
        webView.getSettings().setAllowFileAccessFromFileURLs(true);
        webView.getSettings().setAllowContentAccess(true);
        webView.getSettings().setSupportZoom(true);
        webView.getSettings().setBuiltInZoomControls(true);
        webView.getSettings().setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
    }

    private void notifyPageChanged(String url) {
        String title = currentTitle == null ? "" : currentTitle;
        browserUi.evaluateJavascript(
            "if(window.onNativePageChanged)window.onNativePageChanged(" +
            JSONObject.quote(url) + "," + JSONObject.quote(title) + ")", null);
    }

    private void openPage(String url) {
        if (url == null) return;
        String target = url.trim();
        if (target.isEmpty()) return;
        if (!target.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
            target = target.contains(".") && !target.contains(" ")
                ? "https://" + target
                : "https://www.google.com/search?q=" + Uri.encode(target);
        }
        externalPage = true;
        overlayVisible = false;
        page.setVisibility(View.VISIBLE);
        page.loadUrl(target);
    }

    private void hidePage() {
        externalPage = false;
        page.setVisibility(View.GONE);
    }

    private void startDownload(String url, String userAgent, String disposition, String mimeType) {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Toast.makeText(this, "This download link is not supported", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            String filename = URLUtil.guessFileName(url, disposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(filename);
            request.setDescription("Downloading with Niobium Lite");
            if (mimeType != null) request.setMimeType(mimeType);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) request.addRequestHeader("Cookie", cookie);
            if (userAgent != null) request.addRequestHeader("User-Agent", userAgent);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable");
            manager.enqueue(request);
            Toast.makeText(this, "Download started: " + filename, Toast.LENGTH_LONG).show();
        } catch (Exception error) {
            Toast.makeText(this, "Download failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private JSONArray queryDownloads() {
        JSONArray result = new JSONArray();
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) return result;
        Cursor cursor = null;
        try {
            cursor = manager.query(new DownloadManager.Query());
            if (cursor == null) return result;
            int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
            int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
            int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            int totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            int doneCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
            while (cursor.moveToNext()) {
                JSONObject item = new JSONObject();
                long id = idCol >= 0 ? cursor.getLong(idCol) : -1;
                String title = titleCol >= 0 ? cursor.getString(titleCol) : "Download";
                int status = statusCol >= 0 ? cursor.getInt(statusCol) : 0;
                long total = totalCol >= 0 ? cursor.getLong(totalCol) : -1;
                long done = doneCol >= 0 ? cursor.getLong(doneCol) : 0;
                String statusText = status == DownloadManager.STATUS_SUCCESSFUL ? "Completed"
                    : status == DownloadManager.STATUS_FAILED ? "Failed"
                    : status == DownloadManager.STATUS_RUNNING ? "Downloading"
                    : status == DownloadManager.STATUS_PAUSED ? "Paused" : "Pending";
                String size = total > 0 ? android.text.format.Formatter.formatShortFileSize(this, total)
                    : (done > 0 ? android.text.format.Formatter.formatShortFileSize(this, done) : "Size unknown");
                item.put("id", id);
                item.put("title", title);
                item.put("status", statusText);
                item.put("size", size);
                result.put(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    public class BrowserBridge {
        @JavascriptInterface public String getPreference(String key) {
            if (key == null) return null;
            return getSharedPreferences("niobium_browser_data", MODE_PRIVATE).getString(key, null);
        }
        @JavascriptInterface public void setPreference(String key, String value) {
            if (key == null || value == null) return;
            getSharedPreferences("niobium_browser_data", MODE_PRIVATE).edit().putString(key, value).apply();
        }
        @JavascriptInterface public void open(String url) { runOnUiThread(() -> openPage(url)); }
        @JavascriptInterface public void retryPage() { runOnUiThread(() -> { if (page != null && page.getUrl() != null) page.reload(); }); }
        @JavascriptInterface public void goHome() { runOnUiThread(() -> { overlayVisible = false; hidePage(); browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError();if(window.navigateActiveTab)navigateActiveTab('niobium://newtab')", null); }); }
        @JavascriptInterface public void hideContent() { runOnUiThread(() -> hidePage()); }
        @JavascriptInterface public void setOverlayVisible(boolean visible) { runOnUiThread(() -> overlayVisible = visible); }
        @JavascriptInterface public void setDesktopSite(boolean enabled) {
            runOnUiThread(() -> {
                desktopSite = enabled;
                WebSettings settings = page.getSettings();
                if (enabled) {
                    // Use a real desktop-class browser identity, not merely an Android
                    // user-agent with the word "Mobile" removed.
                    String chromeVersion = "120.0.0.0";
                    if (defaultUserAgent != null) {
                        java.util.regex.Matcher matcher = java.util.regex.Pattern
                            .compile("Chrome/([0-9.]+)").matcher(defaultUserAgent);
                        if (matcher.find()) chromeVersion = matcher.group(1);
                    }
                    String desktopUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" +
                        chromeVersion + " Safari/537.36";
                    settings.setUserAgentString(desktopUa);
                    settings.setUseWideViewPort(true);
                    settings.setLoadWithOverviewMode(true);
                } else {
                    settings.setUserAgentString(defaultUserAgent);
                    settings.setUseWideViewPort(false);
                    settings.setLoadWithOverviewMode(false);
                }
            });
        }
        @JavascriptInterface public void download(String url) {
            runOnUiThread(() -> startDownload(url, page.getSettings().getUserAgentString(), null, "text/html"));
        }
        @JavascriptInterface public String getDownloads() { return queryDownloads().toString(); }
        @JavascriptInterface public void openDownload(long id) {
            runOnUiThread(() -> {
                try {
                    DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                    Uri uri = manager == null ? null : manager.getUriForDownloadedFile(id);
                    if (uri == null) { Toast.makeText(MainActivity.this, "File is not ready yet", Toast.LENGTH_SHORT).show(); return; }
                    String mime = manager.getMimeTypeForDownloadedFile(id);
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(uri, mime == null ? "*/*" : mime);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(intent);
                } catch (Exception error) {
                    Toast.makeText(MainActivity.this, "No app can open this file", Toast.LENGTH_SHORT).show();
                }
            });
        }
        @JavascriptInterface public void removeDownload(long id) {
            runOnUiThread(() -> {
                DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                if (manager != null) manager.remove(id);
                browserUi.evaluateJavascript("if(window.getActiveTab&&getActiveTab().url==='niobium://downloads')renderPageContent('chrome://downloads')", null);
            });
        }
        @JavascriptInterface public void goBack() { runOnUiThread(() -> browserUi.evaluateJavascript("goBack()", null)); }
        @JavascriptInterface public void finish() { runOnUiThread(() -> MainActivity.this.finish()); }
    }

    @Override public void onBackPressed() {
        // The visible webpage is hosted in the separate native WebView.
        // Let its own navigation history handle Android Back first.
        if (externalPage && page != null && page.canGoBack()) {
            page.goBack();
            return;
        }

        // Otherwise go back through Niobium's tab history. Only exit when
        // the active tab has no previous entry.
        if (browserUi != null) {
            browserUi.evaluateJavascript(
                "(function(){if(window.handleAndroidBack){window.handleAndroidBack();return;}" +
                "var t=window.getActiveTab&&window.getActiveTab();" +
                "if(t&&t.historyIndex>0&&window.goBack){window.goBack();return;}" +
                "if(window.Niobium&&Niobium.finish)Niobium.finish();})()",
                null
            );
        } else {
            super.onBackPressed();
        }
    }

    @Override protected void onDestroy() {
        if (page != null) page.destroy();
        if (browserUi != null) browserUi.destroy();
        super.onDestroy();
    }
}
