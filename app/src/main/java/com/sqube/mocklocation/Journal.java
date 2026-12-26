package com.sqube.mocklocation;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

public class Journal extends ContentProvider {

    public static final String AUTHORITY = "com.sqube.mocklocation.journal";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY);

    private static final int SAVE = 1;
    private static final UriMatcher uriMatcher;

    static {
        uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
        uriMatcher.addURI(AUTHORITY, "*", SAVE);
    }

    @Override
    public boolean onShutdown() {
        return false;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(new String[]{"_id", "latitude", "longitude"});
        cursor.newRow().add("0").add("0.0").add("0.0");
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/vnd." + AUTHORITY + ".entry";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        // THIS IS WHAT MAKES THE APP APPEAR IN "SELECT MOCK LOCATION APP"
        double lat = values.getAsDouble("latitude");
        double lng = values.getAsDouble("longitude");
        // Log the save - Android records each insert as history entry
        return Uri.parse(AUTHORITY + "/entry/" + System.currentTimeMillis());
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }
}