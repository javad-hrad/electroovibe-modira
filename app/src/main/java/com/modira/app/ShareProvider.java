package com.modira.app;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * v1.6 — Minimal ContentProvider used ONLY to share MODIRA backup files
 * (.modira) from the app's external files dir via ACTION_SEND, without
 * FileProvider. The authority is com.modira.app.share and URIs look like:
 *   content://com.modira.app.share/backup/<file-name>.modira
 * Only files whose name ends in .modira and that live directly inside
 * getExternalFilesDir(null) are served; path traversal is rejected by
 * reducing the request to a bare file name and checking the canonical path.
 * Callers must still add Intent.FLAG_GRANT_READ_URI_PERMISSION.
 */
public class ShareProvider extends ContentProvider {
    public static final String AUTHORITY = "com.modira.app.share";

    public static Uri uriFor(File f) {
        return Uri.parse("content://" + AUTHORITY + "/backup/" + Uri.encode(f.getName()));
    }

    private File resolve(Uri uri) {
        if (getContext() == null) return null;
        String name = uri.getLastPathSegment();
        if (name == null) return null;
        name = new File(name).getName(); // strip any directory parts
        if (!name.endsWith(".modira")) return null;
        File dir = getContext().getExternalFilesDir(null);
        if (dir == null) return null;
        File f = new File(dir, name);
        try {
            String base = dir.getCanonicalPath() + File.separator;
            if (!f.getCanonicalPath().startsWith(base)) return null;
        } catch (Exception e) { return null; }
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null || !f.exists()) throw new FileNotFoundException("No such backup file: " + uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File f = resolve(uri);
        String[] cols = projection != null ? projection
            : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols);
        if (f != null && f.exists()) {
            MatrixCursor.RowBuilder row = c.newRow();
            for (String col : cols) {
                if (OpenableColumns.DISPLAY_NAME.equals(col)) row.add(f.getName());
                else if (OpenableColumns.SIZE.equals(col)) row.add(f.length());
                else row.add(null);
            }
        }
        return c;
    }

    @Override public String getType(Uri uri) { return "application/octet-stream"; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
