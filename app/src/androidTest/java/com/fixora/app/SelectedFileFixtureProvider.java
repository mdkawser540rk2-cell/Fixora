package com.fixora.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Test APK only; standalone process must not depend on the target APK's Kotlin runtime. */
public final class SelectedFileFixtureProvider extends ContentProvider {
    public static final String AUTHORITY = "com.fixora.app.debug.test.fixture.documents";
    public static final String TARGET = "com.fixora.app.debug";
    public static final Uri URI = DocumentsContract.buildDocumentUri(AUTHORITY, "fixture");
    public static final Uri DIRECTORY = DocumentsContract.buildDocumentUri(AUTHORITY, "directory");
    // This URI is separate from the documents whose grants are revoked in tests.
    public static final Uri CONTROL = Uri.parse("content://" + AUTHORITY + "/control");
    private static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    private static final int WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private File file() { return new File(getContext().getCacheDir(), "selected-file-fixture.txt"); }
    @Override public boolean onCreate() { return true; }
    private void requireGrant(Uri uri, int flag) {
        if (!URI.equals(uri) && !DIRECTORY.equals(uri)) throw new SecurityException("Unknown fixture URI");
        if (getContext().checkUriPermission(uri, Binder.getCallingPid(), Binder.getCallingUid(), flag)
                != PackageManager.PERMISSION_GRANTED) throw new SecurityException("Fixture grant missing");
    }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        requireGrant(uri, READ);
        String[] columns = projection != null ? projection : new String[] {Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE, Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS};
        MatrixCursor cursor = new MatrixCursor(columns);
        File f = file();
        boolean directory = DIRECTORY.equals(uri);
        if (directory || f.exists()) {
            Object[] values = new Object[columns.length];
            for (int i=0; i<columns.length; i++) {
                switch (columns[i]) {
                    case Document.COLUMN_DISPLAY_NAME: values[i] = directory ? "fixture-folder" : f.getName(); break;
                    case Document.COLUMN_SIZE: values[i] = directory ? null : Long.valueOf(f.length()); break;
                    case Document.COLUMN_MIME_TYPE: values[i] = directory ? Document.MIME_TYPE_DIR : "text/plain"; break;
                    case Document.COLUMN_FLAGS: values[i] = Document.FLAG_SUPPORTS_DELETE; break;
                    case Document.COLUMN_DOCUMENT_ID: values[i] = directory ? "directory" : "fixture"; break;
                    default: values[i] = null;
                }
            }
            cursor.addRow(values);
        }
        return cursor;
    }
    @Override public String getType(Uri uri) { return DIRECTORY.equals(uri) ? Document.MIME_TYPE_DIR : "text/plain"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    private void write(String value, boolean append) {
        try (FileOutputStream out = new FileOutputStream(file(), append)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) { throw new IllegalStateException("Fixture IO failed", e); }
    }
    @Override public Bundle call(String method, String arg, Bundle extras) {
        Context ctx = getContext();
        if ("android:deleteDocument".equals(method)) {
            @SuppressWarnings("deprecation")
            Uri uri = extras == null ? null : extras.getParcelable("uri");
            requireGrant(uri, WRITE);
            if (!URI.equals(uri) || !file().delete()) throw new IllegalStateException("Fixture not deleted");
            return new Bundle();
        }
        // Test-only administration: shell bootstraps the control grant; the instrumented
        // target may subsequently use typed Binder IPC with its own UID and matching signer.
        int caller = Binder.getCallingUid();
        boolean shell = caller == 2000;
        if (!shell) {
            boolean authorized = false;
            String[] packages = ctx.getPackageManager().getPackagesForUid(caller);
            if (packages != null) {
                for (String pkg : packages) {
                    if (TARGET.equals(pkg) && ctx.getPackageManager().checkSignatures(
                            caller, android.os.Process.myUid()) == PackageManager.SIGNATURE_MATCH) {
                        authorized = ctx.checkUriPermission(CONTROL, Binder.getCallingPid(), caller, READ)
                                == PackageManager.PERMISSION_GRANTED;
                    }
                }
            }
            if (!authorized) throw new SecurityException("Fixture control grant required");
        }
        // Execute grants as the provider owner, not the incoming Binder caller.
        long token = Binder.clearCallingIdentity();
        try {
            switch (method) {
                case "reset":
                    ctx.revokeUriPermission(URI, READ | WRITE);
                    ctx.revokeUriPermission(DIRECTORY, READ | WRITE);
                    write("hello fixture", false);
                    if (shell) ctx.grantUriPermission(TARGET, CONTROL, READ);
                    ctx.grantUriPermission(TARGET, URI, READ | WRITE);
                    ctx.grantUriPermission(TARGET, DIRECTORY, READ | WRITE);
                    break;
                case "revoke": ctx.revokeUriPermission(URI, READ | WRITE); break;
                case "readOnly":
                    ctx.revokeUriPermission(URI, READ | WRITE);
                    ctx.grantUriPermission(TARGET, URI, READ);
                    break;
                case "change": write(" changed", true); break;
                case "cleanup":
                    ctx.revokeUriPermission(URI, READ | WRITE);
                    ctx.revokeUriPermission(DIRECTORY, READ | WRITE);
                    if (file().exists() && !file().delete()) throw new IllegalStateException("Fixture cleanup failed");
                    break;
                default: throw new UnsupportedOperationException(method);
            }
            Bundle result = new Bundle();
            result.putBoolean("exists", file().exists());
            result.putLong("size", file().exists() ? file().length() : -1L);
            result.putBoolean("fixture_ok", true);
            return result;
        } finally { Binder.restoreCallingIdentity(token); }
    }
}
