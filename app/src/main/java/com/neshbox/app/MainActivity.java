package com.neshbox.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;

import java.io.IOException;
import java.io.OutputStream;

public final class MainActivity extends AppCompatActivity {
    private static final int REQUEST_OPEN_FILE = 4101;
    private static final int REQUEST_SAVE_BACKUP = 4102;
    private static final String APP_ASSET_URL =
            "https://appassets.androidplatform.net/assets/www/index.html";
    private static final String REMOTE_SITE_URL = "https://androidplatform.net";

    private WebView webView;
    private ValueCallback<Uri[]> pendingFileCallback;
    private String pendingBackupBase64;
    private boolean gameRunning;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setImmersiveMode();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        webView = new WebView(this);
        setContentView(webView);

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .addPathHandler("/res/", new WebViewAssetLoader.ResourcesPathHandler(this))
                .build();

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("https".equals(uri.getScheme())
                        && ("appassets.androidplatform.net".equalsIgnoreCase(uri.getHost())
                        || "androidplatform.net".equalsIgnoreCase(uri.getHost())
                        || uri.getHost() != null
                        && uri.getHost().toLowerCase().endsWith(".androidplatform.net"))) {
                    return false;
                }
                if ("https".equals(uri.getScheme())) {
                    openExternalUrl(uri);
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url.startsWith("https://appassets.androidplatform.net/")) {
                    view.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
                } else {
                    view.removeJavascriptInterface("AndroidBridge");
                }
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams) {
                if (pendingFileCallback != null) {
                    pendingFileCallback.onReceiveValue(null);
                }
                pendingFileCallback = filePathCallback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                        "application/x-shockwave-flash",
                        "application/json",
                        "image/jpeg",
                        "image/png",
                        "image/webp"
                });
                try {
                    startActivityForResult(intent, REQUEST_OPEN_FILE);
                    return true;
                } catch (ActivityNotFoundException exception) {
                    pendingFileCallback = null;
                    filePathCallback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "No file picker is available", Toast.LENGTH_LONG)
                            .show();
                    return false;
                }
            }
        });
        webView.setBackgroundColor(0xFF131315);
        webView.loadUrl(APP_ASSET_URL);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (gameRunning) {
                    webView.evaluateJavascript(
                            "window.NeshBox && window.NeshBox.exitGameFromAndroid()", null);
                    setGameOrientation(false);
                } else if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    finish();
                }
            }
        });
    }

    private void setImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void setGameOrientation(boolean landscape) {
        gameRunning = landscape;
        setRequestedOrientation(landscape
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setImmersiveMode();
    }

    private void openRemoteSite() {
        webView.removeJavascriptInterface("AndroidBridge");
        webView.loadUrl(REMOTE_SITE_URL);
    }

    private void openExternalUrl(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No browser is available", Toast.LENGTH_LONG).show();
        }
    }

    private void createBackupDocument(String base64) {
        pendingBackupBase64 = base64;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "neshbox_backup.json");
        try {
            startActivityForResult(intent, REQUEST_SAVE_BACKUP);
        } catch (ActivityNotFoundException exception) {
            pendingBackupBase64 = null;
            Toast.makeText(this, "No document provider is available", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OPEN_FILE) {
            if (pendingFileCallback != null) {
                Uri[] result = resultCode == RESULT_OK && data != null && data.getData() != null
                        ? new Uri[]{data.getData()}
                        : null;
                pendingFileCallback.onReceiveValue(result);
                pendingFileCallback = null;
            }
            return;
        }

        if (requestCode == REQUEST_SAVE_BACKUP) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null
                    && pendingBackupBase64 != null) {
                writeBackup(data.getData(), pendingBackupBase64);
            }
            pendingBackupBase64 = null;
        }
    }

    private void writeBackup(Uri destination, String base64) {
        try (OutputStream output = getContentResolver().openOutputStream(destination)) {
            if (output == null) {
                throw new IOException("Unable to open the selected backup destination");
            }
            output.write(Base64.decode(base64, Base64.DEFAULT));
            Toast.makeText(this, "Backup exported", Toast.LENGTH_SHORT).show();
        } catch (IOException | IllegalArgumentException exception) {
            Toast.makeText(this, "Backup export failed: " + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (pendingFileCallback != null) {
            pendingFileCallback.onReceiveValue(null);
            pendingFileCallback = null;
        }
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidBridge");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class AndroidBridge {
        @JavascriptInterface
        public void setLandscape(boolean landscape) {
            runOnUiThread(() -> setGameOrientation(landscape));
        }

        @JavascriptInterface
        public void saveBackup(String base64) {
            if (base64 == null || base64.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(
                        MainActivity.this, "Backup is empty", Toast.LENGTH_LONG).show());
                return;
            }
            runOnUiThread(() -> createBackupDocument(base64));
        }

        @JavascriptInterface
        public void openWebsite() {
            runOnUiThread(MainActivity.this::openRemoteSite);
        }
    }
}
