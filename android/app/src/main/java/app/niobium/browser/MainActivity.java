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
import android.widget.ImageView;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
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
    private LinearLayout nativeAdPanel;
    private NativeAd loadedNativeAd;
    private boolean homeScreenVisible;
    private boolean adsInitialized;
    private boolean nativeAdRequested;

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
        nativeAdPanel = new LinearLayout(this);
        nativeAdPanel.setOrientation(LinearLayout.VERTICAL);
        nativeAdPanel.setPadding(dp(10), dp(5), dp(10), dp(7));
        nativeAdPanel.setBackgroundColor(Color.rgb(244, 248, 252));
        nativeAdPanel.setVisibility(View.GONE);
        FrameLayout.LayoutParams adPanelParams = new FrameLayout.LayoutParams(-1, dp(146), Gravity.BOTTOM);
        root.addView(nativeAdPanel, adPanelParams);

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
                pageLoadFailed = false;
                overlayVisible = false;
                browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError();if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
            }
            @Override public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                browserUi.evaluateJavascript("if(window.recordNativeVisit)recordNativeVisit(" + JSONObject.quote(url) + "," + JSONObject.quote(currentTitle) + ")", null);
                if (!pageLoadFailed) {
                    overlayVisible = false;
                    browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError()", null);
                }
                notifyPageChanged(url);
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    String message = error == null ? "Page failed to load" : error.getDescription().toString();
                    pageLoadFailed = true;
                    overlayVisible = true;
                    browserUi.evaluateJavascript("if(window.showOfflineError)showOfflineError(" + JSONObject.quote(view.getUrl()) + "," + JSONObject.quote(message) + ")", null);
                }
            }
        });

        setContentView(root);
        browserUi.loadUrl("file:///android_asset/index.html");
        showStudioSplash();
    }



    private void setNativeAdPanelVisible(boolean visible) {
        if (nativeAdPanel == null || browserUi == null) return;
        nativeAdPanel.setVisibility(visible ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) browserUi.getLayoutParams();
        params.bottomMargin = visible ? dp(146) : 0;
        browserUi.setLayoutParams(params);
    }

    private void requestNativeAd() {
        if (nativeAdRequested || isFinishing() || isDestroyed()) return;
        nativeAdRequested = true;
        boolean debugBuild = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        String adUnitId = debugBuild
            ? "ca-app-pub-3940256099942544/2247696110"
            : "ca-app-pub-7265515878614953/5236194275";
        AdLoader loader = new AdLoader.Builder(this, adUnitId)
            .forNativeAd(ad -> {
                if (isFinishing() || isDestroyed()) { ad.destroy(); return; }
                if (loadedNativeAd != null) loadedNativeAd.destroy();
                loadedNativeAd = ad;
                showNativeAdIfNeeded();
            })
            .withAdListener(new AdListener() {
                @Override public void onAdFailedToLoad(LoadAdError error) {
                    nativeAdRequested = false;
                    android.util.Log.w("NiobiumAds", "Native ad failed: " + error.getMessage());
                }
            })
            .build();
        loader.loadAd(new AdRequest.Builder().build());
    }

    private void showNativeAdIfNeeded() {
        if (!homeScreenVisible || loadedNativeAd == null || nativeAdPanel == null) return;
        nativeAdPanel.removeAllViews();
        TextView attribution = new TextView(this);
        attribution.setText("Ad");
        attribution.setTextColor(Color.rgb(90, 100, 112));
        attribution.setTextSize(10);
        attribution.setPadding(dp(2), 0, 0, dp(3));
        nativeAdPanel.addView(attribution, new LinearLayout.LayoutParams(-1, dp(17)));

        NativeAdView adView = new NativeAdView(this);
        GradientDrawable card = new GradientDrawable();
        card.setColor(Color.WHITE);
        card.setCornerRadius(dp(12));
        card.setStroke(dp(1), Color.rgb(225, 232, 240));
        adView.setBackground(card);
        adView.setPadding(dp(10), dp(7), dp(10), dp(7));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        iconParams.rightMargin = dp(10);
        if (loadedNativeAd.getIcon() != null && loadedNativeAd.getIcon().getDrawable() != null) {
            icon.setImageDrawable(loadedNativeAd.getIcon().getDrawable());
            row.addView(icon, iconParams);
            adView.setIconView(icon);
        }

        LinearLayout textColumn = new LinearLayout(this);
        textColumn.setOrientation(LinearLayout.VERTICAL);
        textColumn.setGravity(Gravity.CENTER_VERTICAL);
        TextView headline = new TextView(this);
        headline.setText(loadedNativeAd.getHeadline());
        headline.setTextColor(Color.rgb(25, 35, 50));
        headline.setTextSize(14);
        headline.setTypeface(null, android.graphics.Typeface.BOLD);
        headline.setMaxLines(1);
        textColumn.addView(headline, new LinearLayout.LayoutParams(-1, -2));
        adView.setHeadlineView(headline);
        if (loadedNativeAd.getBody() != null && !loadedNativeAd.getBody().isEmpty()) {
            TextView body = new TextView(this);
            body.setText(loadedNativeAd.getBody());
            body.setTextColor(Color.rgb(90, 100, 112));
            body.setTextSize(11);
            body.setMaxLines(2);
            textColumn.addView(body, new LinearLayout.LayoutParams(-1, -2));
            adView.setBodyView(body);
        }
        row.addView(textColumn, new LinearLayout.LayoutParams(0, -2, 1));

        if (loadedNativeAd.getCallToAction() != null && !loadedNativeAd.getCallToAction().isEmpty()) {
            TextView cta = new TextView(this);
            cta.setText(loadedNativeAd.getCallToAction());
            cta.setTextColor(Color.WHITE);
            cta.setTextSize(11);
            cta.setTypeface(null, android.graphics.Typeface.BOLD);
            cta.setGravity(Gravity.CENTER);
            cta.setPadding(dp(10), dp(8), dp(10), dp(8));
            GradientDrawable ctaBg = new GradientDrawable();
            ctaBg.setColor(Color.rgb(14, 165, 233));
            ctaBg.setCornerRadius(dp(9));
            cta.setBackground(ctaBg);
            LinearLayout.LayoutParams ctaParams = new LinearLayout.LayoutParams(-2, -2);
            ctaParams.leftMargin = dp(8);
            row.addView(cta, ctaParams);
            adView.setCallToActionView(cta);
        }
        adView.addView(row, new FrameLayout.LayoutParams(-1, -1));
        adView.setNativeAd(loadedNativeAd);
        nativeAdPanel.addView(adView, new LinearLayout.LayoutParams(-1, dp(108)));
        setNativeAdPanelVisible(true);
    }

    private void setHomeScreen(boolean visible) {
        homeScreenVisible = visible;
        if (!visible) {
            setNativeAdPanelVisible(false);
            return;
        }
        if (loadedNativeAd != null) {
            showNativeAdIfNeeded();
            return;
        }
        setNativeAdPanelVisible(false);
        if (!adsInitialized) {
            adsInitialized = true;
            MobileAds.initialize(this, status -> runOnUiThread(this::requestNativeAd));
        } else {
            requestNativeAd();
        }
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
        @JavascriptInterface public void setHomeScreen(boolean visible) { runOnUiThread(() -> MainActivity.this.setHomeScreen(visible)); }
        @JavascriptInterface public void open(String url) { runOnUiThread(() -> openPage(url)); }
        @JavascriptInterface public void retryPage() { runOnUiThread(() -> { if (page != null && page.getUrl() != null) page.reload(); }); }
        @JavascriptInterface public void goHome() { runOnUiThread(() -> { overlayVisible = false; hidePage(); browserUi.evaluateJavascript("if(window.hideOfflineError)hideOfflineError();if(window.createNewTab)createNewTab('niobium://newtab')", null); }); }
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
                browserUi.evaluateJavascript("if(window.getActiveTab&&getActiveTab().url==='niobium://downloads')renderPageContent('chrome://downloads')", null);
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
        if (loadedNativeAd != null) { loadedNativeAd.destroy(); loadedNativeAd = null; }
        if (page != null) page.destroy();
        if (browserUi != null) browserUi.destroy();
        super.onDestroy();
    }
}
