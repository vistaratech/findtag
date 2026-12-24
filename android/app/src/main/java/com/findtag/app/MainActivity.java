package com.findtag.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** The FindTag web app, plus a door to the Bluetooth screen. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        // The page sees window.FindTagApp and shows its "Find nearby" button.
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void openNearby() {
                runOnUiThread(() -> startActivity(new Intent(MainActivity.this, NearbyActivity.class)));
            }
        }, "FindTagApp");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (url.toString().startsWith(Api.SERVER + "/")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url)); // maps, phone calls
                } catch (ActivityNotFoundException ignored) {
                    // nothing on this phone opens that link
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                view.loadDataWithBaseURL(null, "<body style='font-family:sans-serif;background:#fef5e1;padding:32px'>"
                        + "<h2>Cannot reach FindTag</h2><p>Connect the phone to the laptop with USB and check that the "
                        + "server is running.</p><p><a href='" + Api.SERVER + "/#/home'>Try again</a></p></body>",
                        "text/html", "utf-8", null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() { // also shows the page's confirm boxes
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                boolean allowed = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;
                callback.invoke(origin, allowed && origin.startsWith(Api.SERVER), false);
            }
        });

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.CREAM);
        frame.addView(web);
        Ui.fit(frame);
        setContentView(frame);
        web.loadUrl(Api.SERVER + "/#/home");
    }

    @Override
    protected void onResume() {
        super.onResume();
        TagService.resume(this); // watching stays on once the user has started it
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
