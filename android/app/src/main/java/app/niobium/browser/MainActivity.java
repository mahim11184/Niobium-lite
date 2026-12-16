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
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.widget.FrameLayout;
import android.widget.Toast;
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
    private long splashShownAt;
    private boolean browserUiReady;

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CookieManager.getInstance().setAcceptCookie(true);
        defaultUserAgent = WebSettings.getDefaultUserAgent(this);
        buildBrowser();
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
            if (externalPage && !overlayVisible && event.getY() >= dp(59)) {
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
                browserUi.evaluateJavascript("if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
            }
            @Override public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                browserUi.evaluateJavascript("if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
                notifyPageChanged(url);
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    String message = error == null ? "Page failed to load" : error.getDescription().toString();
                    browserUi.evaluateJavascript("if(window.showToast)showToast(" + JSONObject.quote(message) + ")", null);
                }
            }
        });

        setContentView(root);
        browserUi.loadUrl("file:///android_asset/index.html");
        showStudioSplash();
    }


    private void showStudioSplash() {
        FrameLayout splash = new FrameLayout(this);
        GradientDrawable background = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] { Color.rgb(5, 32, 67), Color.rgb(10, 91, 157), Color.rgb(4, 43, 91) }
        );
        splash.setBackground(background);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(-1, -1);
        contentParams.leftMargin = dp(28);
        contentParams.rightMargin = dp(28);
        splash.addView(content, contentParams);

        TextView brand = new TextView(this);
        brand.setText("MAHIM STUDIOS");
        brand.setTextColor(Color.rgb(155, 218, 255));
        brand.setTextSize(13);
        brand.setLetterSpacing(0.28f);
        brand.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(-1, -2);
        brandParams.bottomMargin = dp(18);
        content.addView(brand, brandParams);

        TextView logo = new TextView(this);
        logo.setText("N");
        logo.setTextColor(Color.WHITE);
        logo.setTextSize(54);
        logo.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] { Color.rgb(28, 181, 238), Color.rgb(27, 105, 220) });
        logoBg.setShape(GradientDrawable.OVAL);
        logo.setBackground(logoBg);
        logo.setElevation(dp(12));
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(104), dp(104));
        logoParams.gravity = Gravity.CENTER_HORIZONTAL;
        logoParams.bottomMargin = dp(20);
        content.addView(logo, logoParams);

        TextView appName = new TextView(this);
        appName.setText("Niobium Lite");
        appName.setTextColor(Color.WHITE);
        appName.setTextSize(27);
        appName.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        appName.setGravity(Gravity.CENTER);
        content.addView(appName, new LinearLayout.LayoutParams(-1, -2));

        TextView loading = new TextView(this);
        loading.setText("Preparing your browser");
        loading.setTextColor(Color.rgb(190, 220, 245));
        loading.setTextSize(13);
        loading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(-1, -2);
        loadingParams.topMargin = dp(9);
        loadingParams.bottomMargin = dp(25);
        content.addView(loading, loadingParams);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgress(0);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(103, 211, 255)));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x557db6df));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(176), dp(4));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(progress, progressParams);

        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        studioSplash = splash;
        splashShownAt = android.os.SystemClock.elapsedRealtime();
        splash.setAlpha(1f);
        logo.setScaleX(0.82f);
        logo.setScaleY(0.82f);
        logo.setAlpha(0f);
        brand.setAlpha(0f);
        appName.setAlpha(0f);
        loading.setAlpha(0f);

        AnimatorSet entrance = new AnimatorSet();
        entrance.playTogether(
            ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f),
            ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.82f, 1f),
            ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.82f, 1f),
            ObjectAnimator.ofFloat(brand, View.ALPHA, 0f, 1f),
            ObjectAnimator.ofFloat(appName, View.ALPHA, 0f, 1f),
            ObjectAnimator.ofFloat(loading, View.ALPHA, 0f, 1f)
        );
        entrance.setDuration(650);
        entrance.setInterpolator(new DecelerateInterpolator());
        entrance.start();

        ObjectAnimator bar = ObjectAnimator.ofInt(progress, "progress", 0, 1000);
        bar.setDuration(2700);
        bar.setInterpolator(new DecelerateInterpolator(1.25f));
        bar.start();

    }

    private void hideStudioSplashWhenReady() {
        if (!browserUiReady || studioSplash == null || isFinishing() || isDestroyed()) return;
        long elapsed = android.os.SystemClock.elapsedRealtime() - splashShownAt;
        long remaining = Math.max(0L, 1200L - elapsed);
        new android.os.Handler(getMainLooper()).postDelayed(() -> {
            if (studioSplash == null || isFinishing() || isDestroyed()) return;
            View splash = studioSplash;
            studioSplash = null;
            ObjectAnimator fade = ObjectAnimator.ofFloat(splash, View.ALPHA, 1f, 0f);
            fade.setDuration(320);
            fade.setInterpolator(new DecelerateInterpolator());
            fade.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (root != null) root.removeView(splash);
                }
            });
            fade.start();
        }, remaining);
    }

    private void configureWebView(WebView webView) {
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setDatabaseEnabled(true);
        webView.getSettings().setAllowFileAccess(true);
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
        @JavascriptInterface public void hideContent() { runOnUiThread(() -> hidePage()); }
        @JavascriptInterface public void setOverlayVisible(boolean visible) { runOnUiThread(() -> overlayVisible = visible); }
        @JavascriptInterface public void setDesktopSite(boolean enabled) {
            runOnUiThread(() -> {
                desktopSite = enabled;
                String ua = defaultUserAgent == null ? "" : defaultUserAgent;
                if (enabled) ua = ua.replace(" Mobile", "").replace("; wv", "");
                page.getSettings().setUserAgentString(ua);
                if (externalPage && page.getUrl() != null) page.reload();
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
                browserUi.evaluateJavascript("if(window.getActiveTab&&getActiveTab().url==='chrome://downloads')renderPageContent('chrome://downloads')", null);
            });
        }
        @JavascriptInterface public void goBack() { runOnUiThread(() -> browserUi.evaluateJavascript("goBack()", null)); }
        @JavascriptInterface public void finish() { runOnUiThread(() -> MainActivity.this.finish()); }
    }

    @Override public void onBackPressed() {
        if (browserUi != null) browserUi.evaluateJavascript("if(window.handleAndroidBack)window.handleAndroidBack();else if(window.Niobium)Niobium.finish()", null);
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (page != null) page.destroy();
        if (browserUi != null) browserUi.destroy();
        super.onDestroy();
    }
}
