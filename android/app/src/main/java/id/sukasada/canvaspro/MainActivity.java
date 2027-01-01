package id.sukasada.canvaspro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.WindowInsets;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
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
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQUEST = 1;
    private static final int CHOOSE_IMAGE_FOLDER_REQUEST = 2;
    private static final int MAX_UPLOAD_IMAGE_EDGE = 2400;
    private static final String PREFERENCES_NAME = "canvaspro_preferences";
    private static final String IMAGE_FOLDER_KEY = "image_folder_uri";
    private static final String APP_HOST = "appassets.androidplatform.net";
    private WebView webView;
    private ValueCallback<Uri[]> fileChooserCallback;
    private byte[] pendingImage;
    private String pendingImageName;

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
        webView.addJavascriptInterface(new ImageFolderBridge(), "CanvasProAndroid");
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
                        Intent fallbackIntent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        fallbackIntent.addCategory(Intent.CATEGORY_OPENABLE);
                        fallbackIntent.setType("image/*");
                        fallbackIntent.putExtra(
                                Intent.EXTRA_ALLOW_MULTIPLE,
                                params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE);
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

        ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                return interceptAppAsset(request.getUrl());
            }
        });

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
            if (!url.startsWith("data:image/jpeg;base64,")) {
                Toast.makeText(this, "Format unduhan tidak didukung.", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                pendingImage = Base64.decode(url.substring(url.indexOf(',') + 1), Base64.DEFAULT);
                pendingImageName = "CanvasPRO.jpg";
                runOnUiThread(this::saveImageOrChooseFolder);
            } catch (IllegalArgumentException exception) {
                pendingImage = null;
                pendingImageName = null;
                Toast.makeText(this, "Tidak dapat menyiapkan gambar untuk disimpan.", Toast.LENGTH_SHORT).show();
            }
        };
    }

    private final class ImageFolderBridge {
        @JavascriptInterface
        public void chooseWhatsAppFolder() {
            runOnUiThread(() -> {
                if (pendingImage != null) {
                    Toast.makeText(MainActivity.this, "Penyimpanan gambar sedang berlangsung.", Toast.LENGTH_SHORT).show();
                    return;
                }
                launchFolderPicker();
            });
        }

        @JavascriptInterface
        public void saveImage(String dataUrl, String fileName) {
            final byte[] image;
            if (dataUrl == null || !dataUrl.startsWith("data:image/jpeg;base64,")
                    || fileName == null || !fileName.matches("[A-Za-z0-9_.-]+\\.jpg")) {
                notifyWebSaveResult(false, "Gambar tidak valid. Silakan coba lagi.");
                return;
            }
            try {
                image = Base64.decode(dataUrl.substring(dataUrl.indexOf(',') + 1), Base64.DEFAULT);
            } catch (IllegalArgumentException exception) {
                notifyWebSaveResult(false, "Tidak dapat menyiapkan gambar untuk disimpan.");
                return;
            }
            runOnUiThread(() -> {
                if (pendingImage != null) {
                    notifyWebSaveResult(false, "Penyimpanan gambar sedang berlangsung.");
                    return;
                }
                pendingImage = image;
                pendingImageName = fileName;
                saveImageOrChooseFolder();
            });
        }

        @JavascriptInterface
        public void cleanupUploadedImages() {
            runOnUiThread(MainActivity.this::cleanupUploadedImages);
        }
    }

    private Bitmap decodeSelectedImage(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
                return ImageDecoder.decodeBitmap(source, (decoder, info, sourceObject) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    float scale = Math.min(1f, (float) MAX_UPLOAD_IMAGE_EDGE / Math.max(width, height));
                    if (scale < 1f) {
                        decoder.setTargetSize(
                                Math.max(1, Math.round(width * scale)),
                                Math.max(1, Math.round(height * scale)));
                    }
                });
            } catch (IOException | RuntimeException exception) {
                return decodeWithBitmapFactory(uri);
            }
        }
        return decodeWithBitmapFactory(uri);
    }

    private Bitmap decodeWithBitmapFactory(Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("File gambar tidak dapat dibuka.");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(bounds.outWidth / options.inSampleSize, bounds.outHeight / options.inSampleSize)
                > MAX_UPLOAD_IMAGE_EDGE) {
            options.inSampleSize *= 2;
        }
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("File gambar tidak dapat dibuka.");
            }
            return BitmapFactory.decodeStream(input, null, options);
        }
    }

    private Uri[] prepareSelectedImages(Uri[] selectedImages) throws IOException {
        File uploadDirectory = getUploadDirectory();
        if (!uploadDirectory.exists() && !uploadDirectory.mkdirs()) {
            throw new IOException("Folder sementara gambar tidak dapat dibuat.");
        }

        Uri[] preparedImages = new Uri[selectedImages.length];
        for (int index = 0; index < selectedImages.length; index++) {
            Uri selectedImage = selectedImages[index];
            Bitmap bitmap = decodeSelectedImage(selectedImage);
            if (bitmap == null) {
                preparedImages[index] = selectedImage;
                continue;
            }

            File convertedImage = File.createTempFile("upload-", ".jpg", uploadDirectory);
            boolean saved = false;
            Bitmap opaqueBitmap = null;
            try {
                Bitmap imageToSave = bitmap;
                if (bitmap.hasAlpha()) {
                    opaqueBitmap = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(opaqueBitmap);
                    canvas.drawColor(Color.WHITE);
                    canvas.drawBitmap(bitmap, 0, 0, null);
                    imageToSave = opaqueBitmap;
                }
                try (FileOutputStream output = new FileOutputStream(convertedImage)) {
                    saved = imageToSave.compress(Bitmap.CompressFormat.JPEG, 90, output);
                    if (!saved) {
                        throw new IOException("Gambar tidak dapat dikonversi.");
                    }
                }
            } finally {
                if (opaqueBitmap != null) {
                    opaqueBitmap.recycle();
                }
                bitmap.recycle();
                if (!saved) {
                    convertedImage.delete();
                }
            }
            preparedImages[index] = new Uri.Builder()
                    .scheme("content")
                    .authority(getPackageName() + ".imagecache")
                    .appendPath("upload")
                    .appendPath(convertedImage.getName())
                    .build();
        }
        return preparedImages;
    }

    private File getUploadDirectory() {
        return new File(getCacheDir(), "canvaspro-upload");
    }

    private void cleanupUploadedImages() {
        File[] files = getUploadDirectory().listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().startsWith("upload-") && file.getName().endsWith(".jpg")) {
                file.delete();
            }
        }
    }

    private void saveImageOrChooseFolder() {
        if (getSavedImageFolder() == null) {
            launchFolderPicker();
        } else {
            saveImageToFolder();
        }
    }

    private Uri getSavedImageFolder() {
        String savedUri = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
                .getString(IMAGE_FOLDER_KEY, null);
        return savedUri == null ? null : Uri.parse(savedUri);
    }

    private void launchFolderPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        Uri savedFolder = getSavedImageFolder();
        if (savedFolder != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.putExtra("android.provider.extra.INITIAL_URI", savedFolder);
        }
        try {
            startActivityForResult(intent, CHOOSE_IMAGE_FOLDER_REQUEST);
        } catch (ActivityNotFoundException exception) {
            finishPendingImage(false, "Pemilih folder tidak tersedia di perangkat ini.");
        }
    }

    private void saveImageToFolder() {
        Uri treeUri = getSavedImageFolder();
        if (treeUri == null || pendingImage == null || pendingImageName == null) {
            finishPendingImage(false, "Pilih folder tujuan sebelum menyimpan gambar.");
            return;
        }
        try {
            String directoryId = android.provider.DocumentsContract.getTreeDocumentId(treeUri);
            Uri directoryUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, directoryId);
            Uri imageUri = android.provider.DocumentsContract.createDocument(
                    getContentResolver(), directoryUri, "image/jpeg", pendingImageName);
            if (imageUri == null) {
                throw new IOException("Tidak dapat membuat file gambar.");
            }
            try (OutputStream output = getContentResolver().openOutputStream(imageUri, "w")) {
                if (output == null) {
                    throw new IOException("Tidak dapat membuka file gambar.");
                }
                output.write(pendingImage);
            }
            finishPendingImage(true, "Gambar tersimpan ke folder pilihan.");
        } catch (IOException | IllegalArgumentException | SecurityException exception) {
            finishPendingImage(false, "Gagal menyimpan. Pilih ulang folder WhatsApp lalu coba lagi.");
        }
    }

    private void finishPendingImage(boolean success, String message) {
        pendingImage = null;
        pendingImageName = null;
        if (webView != null) {
            String escapedMessage = JSONObject.quote(message);
            webView.evaluateJavascript(
                    "window.onCanvasProSaveResult && window.onCanvasProSaveResult("
                            + success + "," + escapedMessage + ");", null);
        } else {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    private void notifyWebSaveResult(boolean success, String message) {
        runOnUiThread(() -> finishPendingImage(success, message));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            ValueCallback<Uri[]> callback = fileChooserCallback;
            fileChooserCallback = null;
            if (callback != null) {
                Uri[] selectedImages = resultCode == RESULT_OK && data != null
                        ? WebChromeClient.FileChooserParams.parseResult(resultCode, data)
                        : null;
                try {
                    callback.onReceiveValue(selectedImages == null ? null : prepareSelectedImages(selectedImages));
                } catch (IOException | IllegalArgumentException | SecurityException exception) {
                    cleanupUploadedImages();
                    callback.onReceiveValue(null);
                    Toast.makeText(this, "Gagal memproses gambar yang dipilih.", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }

        if (requestCode == CHOOSE_IMAGE_FOLDER_REQUEST) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                finishPendingImage(false, "Pemilihan folder dibatalkan.");
                return;
            }
            Uri treeUri = data.getData();
            int takeFlags = data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try {
                getContentResolver().takePersistableUriPermission(treeUri, takeFlags);
            } catch (SecurityException | IllegalArgumentException exception) {
                finishPendingImage(false, "Izin akses folder tidak dapat disimpan. Pilih folder lagi.");
                return;
            }
            getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE).edit()
                    .putString(IMAGE_FOLDER_KEY, treeUri.toString())
                    .apply();
            if (pendingImage != null) {
                saveImageToFolder();
            } else {
                Toast.makeText(this, "Folder tujuan berhasil dipilih.", Toast.LENGTH_SHORT).show();
            }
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
