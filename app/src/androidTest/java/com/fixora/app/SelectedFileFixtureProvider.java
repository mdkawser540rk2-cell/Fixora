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
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Test APK only. Real DocumentsProvider transport; Android enforces URI grants. */
public final class SelectedFileFixtureProvider extends DocumentsProvider {
    public static final String AUTHORITY = "com.fixora.app.debug.test.fixture.documents";
    public static final String TARGET = "com.fixora.app.debug";
    public static final Uri URI = DocumentsContract.buildDocumentUri(AUTHORITY, "fixture");
    public static final Uri DIRECTORY = DocumentsContract.buildDocumentUri(AUTHORITY, "directory");
    public static final Uri CONTROL = Uri.parse("content://com.fixora.app.debug.test.fixture.control");
    private static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    private static final int WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static File file(Context context) { return new File(context.getCacheDir(), "selected-file-fixture.txt"); }

    @Override public boolean onCreate() { return true; }

    @Override public Cursor queryRoots(String[] projection) {
        // No fixture advertised in system picker; tests select known fixture URIs.
        return new MatrixCursor(projection != null ? projection : new String[]{Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE, Root.COLUMN_FLAGS});
    }

    @Override public Cursor queryDocument(String id, String[] projection) throws FileNotFoundException {
        File f = file(getContext());
        boolean directory = "directory".equals(id);
        if (!directory && (!"fixture".equals(id) || !f.exists())) throw new FileNotFoundException(id);
        MatrixCursor cursor = new MatrixCursor(projection != null ? projection : new String[] {
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE, Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS
        });
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String column : cursor.getColumnNames()) {
            switch (column) {
                case Document.COLUMN_DOCUMENT_ID: row.add(id); break;
                case Document.COLUMN_DISPLAY_NAME: row.add(directory ? "fixture-folder" : f.getName()); break;
                case Document.COLUMN_SIZE: row.add(directory ? null : Long.valueOf(f.length())); break;
                case Document.COLUMN_MIME_TYPE: row.add(directory ? Document.MIME_TYPE_DIR : "text/plain"); break;
                case Document.COLUMN_FLAGS: row.add(Document.FLAG_SUPPORTS_DELETE); break;
                default: row.add(null);
            }
        }
        return cursor;
    }

    @Override public Cursor queryChildDocuments(String id, String[] projection, String sortOrder) throws FileNotFoundException {
        if (!"directory".equals(id)) throw new FileNotFoundException(id);
        return new MatrixCursor(projection != null ? projection : new String[]{Document.COLUMN_DOCUMENT_ID});
    }

    @Override public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal signal) throws FileNotFoundException {
        if (!"fixture".equals(id) || !"r".equals(mode)) throw new FileNotFoundException(id);
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public void deleteDocument(String id) throws FileNotFoundException {
        if (!"fixture".equals(id) || !file(getContext()).delete()) throw new FileNotFoundException(id);
    }

    /** Separate test-control authority, never a public document authority. */
    public static final class Control extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public Cursor query(Uri u, String[] p, String s, String[] args, String sort) { throw new UnsupportedOperationException(); }
        @Override public String getType(Uri u) { return null; }
        @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
        @Override public int update(Uri u, ContentValues v, String s, String[] args) { throw new UnsupportedOperationException(); }
        @Override public int delete(Uri u, String s, String[] args) { throw new UnsupportedOperationException(); }

        private void requireTestCaller(Context ctx) {
            int caller = Binder.getCallingUid();
            if (caller == 2000) return; // ADB preflight
            String[] packages = ctx.getPackageManager().getPackagesForUid(caller);
            if (packages != null && ctx.getPackageManager().checkSignatures(caller, android.os.Process.myUid()) == PackageManager.SIGNATURE_MATCH) {
                for (String pkg : packages) if (TARGET.equals(pkg)) return;
            }
            throw new SecurityException("Only the signed instrumentation target or shell may control fixtures");
        }
        private void write(Context ctx, String value, boolean append) {
            try (FileOutputStream out = new FileOutputStream(file(ctx), append)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) { throw new IllegalStateException("Fixture IO failed", e); }
        }
        @Override public Bundle call(String method, String arg, Bundle extras) {
            Context ctx = getContext();
            requireTestCaller(ctx);
            long token = Binder.clearCallingIdentity();
            try {
                switch (method) {
                    case "reset":
                        ctx.revokeUriPermission(URI, READ | WRITE);
                        ctx.revokeUriPermission(DIRECTORY, READ | WRITE);
                        write(ctx, "hello fixture", false);
                        ctx.grantUriPermission(TARGET, URI, READ | WRITE);
                        ctx.grantUriPermission(TARGET, DIRECTORY, READ | WRITE);
                        break;
                    case "revoke": ctx.revokeUriPermission(URI, READ | WRITE); break;
                    case "readOnly":
                        ctx.revokeUriPermission(URI, READ | WRITE);
                        ctx.grantUriPermission(TARGET, URI, READ);
                        break;
                    case "change": write(ctx, " changed", true); break;
                    case "cleanup":
                        ctx.revokeUriPermission(URI, READ | WRITE);
                        ctx.revokeUriPermission(DIRECTORY, READ | WRITE);
                        if (file(ctx).exists() && !file(ctx).delete()) throw new IllegalStateException("Fixture cleanup failed");
                        break;
                    case "state": break;
                    default: throw new UnsupportedOperationException(method);
                }
                int uid;
                try { uid = ctx.getPackageManager().getApplicationInfo(TARGET, 0).uid; }
                catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException("Target missing", e); }
                Bundle result = new Bundle();
                result.putBoolean("fixture_ok", true);
                result.putBoolean("exists", file(ctx).exists());
                result.putLong("size", file(ctx).exists() ? file(ctx).length() : -1L);
                result.putBoolean("read_granted", ctx.checkUriPermission(URI, -1, uid, READ) == PackageManager.PERMISSION_GRANTED);
                result.putBoolean("write_granted", ctx.checkUriPermission(URI, -1, uid, WRITE) == PackageManager.PERMISSION_GRANTED);
                return result;
            } finally { Binder.restoreCallingIdentity(token); }
        }
    }
}
