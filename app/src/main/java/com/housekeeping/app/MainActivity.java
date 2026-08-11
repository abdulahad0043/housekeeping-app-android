package com.housekeeping.app;

import android.os.Bundle;
import android.webkit.WebView;
import androidx.core.splashscreen.SplashScreen;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.WebViewListener;

public class MainActivity extends BridgeActivity {

    // Patches the page's <a download> blob-URL click so it goes through
    // AndroidDownloader.saveBase64AsFile() instead of silently doing nothing,
    // which is what Android's WebView does with blob: downloads by default.
    private static final String DOWNLOAD_INTERCEPT_JS =
        "(function() {" +
        "  if (window.__nativeDownloadPatchInstalled) return;" +
        "  window.__nativeDownloadPatchInstalled = true;" +
        "  var origClick = HTMLAnchorElement.prototype.click;" +
        "  HTMLAnchorElement.prototype.click = function() {" +
        "    try {" +
        "      var href = this.href || '';" +
        "      var downloadName = this.download;" +
        "      if (href.indexOf('blob:') === 0 && downloadName && window.AndroidDownloader) {" +
        "        fetch(href).then(function(res) { return res.blob(); }).then(function(blob) {" +
        "          var reader = new FileReader();" +
        "          reader.onloadend = function() {" +
        "            var base64 = String(reader.result).split(',')[1];" +
        "            window.AndroidDownloader.saveBase64AsFile(base64, downloadName, blob.type || 'application/pdf');" +
        "          };" +
        "          reader.readAsDataURL(blob);" +
        "        });" +
        "        return;" +
        "      }" +
        "    } catch (e) {}" +
        "    return origClick.call(this);" +
        "  };" +
        "})();";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Must be called BEFORE super.onCreate() so the native splash
        // (Theme.SplashScreen / @drawable/splash) actually shows.
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);

        WebView webView = getBridge().getWebView();
        webView.addJavascriptInterface(new AndroidDownloader(this), "AndroidDownloader");

        getBridge().addWebViewListener(new WebViewListener() {
            @Override
            public void onPageLoaded(WebView webView) {
                webView.evaluateJavascript(DOWNLOAD_INTERCEPT_JS, null);
            }
        });
    }

    // Hardware "Back" button: go back inside the web app's history
    // instead of closing the app, when there is somewhere to go back to.
    @Override
    public void onBackPressed() {
        WebView webView = getBridge().getWebView();
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
