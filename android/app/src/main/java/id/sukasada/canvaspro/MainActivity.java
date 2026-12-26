package id.sukasada.canvaspro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.WindowInsets;
import android.webkit.DownloadListener;
import android.webkit.MimeTypeMap;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQUEST = 1;
    private static final int SAVE_IMAGE_REQUEST = 2;
    private static final String APP_HOST = "appassets.androidplatform.net";
    private WebView webView;
    private ValueCallback<Uri[]> fileChooserCallback;
    private byte[] pendingImageDownload;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF0A0A0A);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return interceptAppAsset(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (APP_HOST.equals(uri.getHost())) {
                    return false;
                }
                if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (ActivityNotFoundException exception) {
                    try {
                        Intent fallbackIntent = new Intent(Intent.ACTION_GET_CONTENT);
                        fallbackIntent.addCategory(Intent.CATEGORY_OPENABLE);
                        fallbackIntent.setType("image/*");
                        if (params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                            fallbackIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                        }
                        startActivityForResult(fallbackIntent, FILE_CHOOSER_REQUEST);
                        return true;
                    } catch (ActivityNotFoundException fallbackException) {
                        fileChooserCallback = null;
                        callback.onReceiveValue(null);
                        Toast.makeText(MainActivity.this, "Tidak ada aplikasi untuk memilih gambar.", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                }
            }
        });
        int initialPaddingTop = webView.getPaddingTop();
        webView.setOnApplyWindowInsetsListener((view, insets) -> {
            int statusBarInset = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsets(WindowInsets.Type.statusBars()).top
                    : insets.getSystemWindowInsetTop();
            view.setPadding(
                    view.getPaddingLeft(),
                    initialPaddingTop + statusBarInset,
                    view.getPaddingRight(),
                    view.getPaddingBottom());
            return insets;
        });
        webView.setDownloadListener(createDownloadListener());
        setContentView(webView);
        webView.requestApplyInsets();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                    return interceptAppAsset(request.getUrl());
                }
            });
        }

        webView.loadUrl("https://" + APP_HOST + "/index.html");
    }

    private WebResourceResponse interceptAppAsset(Uri uri) {
        if (!"https".equals(uri.getScheme()) || !APP_HOST.equals(uri.getHost())) {
            return null;
        }

        String path = uri.getPath();
        if (path == null || "/".equals(path)) {
            path = "/index.html";
        }
        String assetPath = path.startsWith("/") ? path.substring(1) : path;
        if (assetPath.contains("..") || assetPath.contains("\\")) {
            return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", null, new ByteArrayInputStream(new byte[0]));
        }

        try {
            String extension = MimeTypeMap.getFileExtensionFromUrl(assetPath).toLowerCase(Locale.ROOT);
            String mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
            if ("webmanifest".equals(extension)) {
                mimeType = "application/manifest+json";
            }
            if (mimeType == null) {
                mimeType = "application/octet-stream";
            }
            String encoding = mimeType.startsWith("text/") || "application/javascript".equals(mimeType)
                    || "application/json".equals(mimeType) || "application/manifest+json".equals(mimeType)
                    ? "UTF-8" : null;
            return new WebResourceResponse(mimeType, encoding, getAssets().open(assetPath));
        } catch (IOException exception) {
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
        }
    }

    private DownloadListener createDownloadListener() {
        return (url, userAgent, contentDisposition, mimeType, contentLength) -> {
            if (!url.startsWith("data:image/png;base64,")) {
                Toast.makeText(this, "Format unduhan tidak didukung.", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                pendingImageDownload = Base64.decode(url.substring(url.indexOf(',') + 1), Base64.DEFAULT);
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/png");
                intent.putExtra(Intent.EXTRA_TITLE, "CanvasPRO.png");
                startActivityForResult(intent, SAVE_IMAGE_REQUEST);
            } catch (ActivityNotFoundException | IllegalArgumentException exception) {
                pendingImageDownload = null;
                Toast.makeText(this, "Tidak dapat menyiapkan gambar untuk disimpan.", Toast.LENGTH_SHORT).show();
            }
        };
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (fileChooserCallback != null) {
                fileChooserCallback.onReceiveValue(
                        resultCode == RESULT_OK && data != null ? WebChromeClient.FileChooserParams.parseResult(resultCode, data) : null);
                fileChooserCallback = null;
            }
            return;
        }

        if (requestCode == SAVE_IMAGE_REQUEST) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingImageDownload != null) {
                try (OutputStream output = getContentResolver().openOutputStream(data.getData())) {
                    if (output == null) {
                        throw new IOException("Tidak dapat membuka file tujuan.");
                    }
                    output.write(pendingImageDownload);
                    Toast.makeText(this, "Gambar berhasil disimpan.", Toast.LENGTH_SHORT).show();
                } catch (IOException exception) {
                    Toast.makeText(this, "Gagal menyimpan gambar.", Toast.LENGTH_SHORT).show();
                }
            }
            pendingImageDownload = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
