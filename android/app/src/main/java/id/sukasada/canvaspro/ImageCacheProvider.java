package id.sukasada.canvaspro;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public class ImageCacheProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return isCachedUpload(uri) ? "image/jpeg" : null;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File file = getCachedUpload(uri);
        if (file == null || !file.isFile()) {
            return null;
        }

        String[] columns = projection == null
                ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
                : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[index])) {
                values[index] = file.getName();
            } else if (OpenableColumns.SIZE.equals(columns[index])) {
                values[index] = file.length();
            }
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = getCachedUpload(uri);
        if (!"r".equals(mode) || file == null || !file.isFile()) {
            throw new FileNotFoundException("Gambar sementara tidak ditemukan.");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Insert is not supported.");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Delete is not supported.");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Update is not supported.");
    }

    private boolean isCachedUpload(Uri uri) {
        return getCachedUpload(uri) != null;
    }

    private File getCachedUpload(Uri uri) {
        if (getContext() == null || uri == null
                || uri.getPathSegments().size() != 2
                || !"upload".equals(uri.getPathSegments().get(0))) {
            return null;
        }
        String fileName = uri.getPathSegments().get(1);
        if (!fileName.matches("upload-[A-Za-z0-9]+\\.jpg")) {
            return null;
        }

        File directory = new File(getContext().getCacheDir(), "canvaspro-upload");
        File file = new File(directory, fileName);
        return file.getParentFile().equals(directory) ? file : null;
    }
}
