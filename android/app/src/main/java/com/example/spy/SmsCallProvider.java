package com.example.spy;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.CallLog;
import android.provider.Telephony;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class SmsCallProvider extends ContentProvider {
    private static final String AUTHORITY = "com.example.spy.smscall";
    private static final String SMS_PATH = "sms";
    private static final String CALLS_PATH = "calls";
    
    private static final int SMS = 1;
    private static final int CALLS = 2;
    
    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
    
    static {
        uriMatcher.addURI(AUTHORITY, SMS_PATH, SMS);
        uriMatcher.addURI(AUTHORITY, CALLS_PATH, CALLS);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                       @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        
        int match = uriMatcher.match(uri);
        ContentResolver contentResolver = getContext().getContentResolver();
        
        switch (match) {
            case SMS:
                return querySms(contentResolver, projection, selection, selectionArgs, sortOrder);
            case CALLS:
                return queryCalls(contentResolver, projection, selection, selectionArgs, sortOrder);
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }
    
    private Cursor querySms(ContentResolver contentResolver, String[] projection, 
                           String selection, String[] selectionArgs, String sortOrder) {
        try {
            return contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection != null ? projection : new String[]{
                    Telephony.Sms.ADDRESS, 
                    Telephony.Sms.BODY, 
                    Telephony.Sms.DATE, 
                    Telephony.Sms.TYPE
                },
                selection,
                selectionArgs,
                sortOrder != null ? sortOrder : Telephony.Sms.DATE + " DESC"
            );
        } catch (Exception e) {
            e.printStackTrace();
            // Return empty cursor on error
            return new MatrixCursor(new String[]{"address", "body", "date", "type"});
        }
    }
    
    private Cursor queryCalls(ContentResolver contentResolver, String[] projection, 
                             String selection, String[] selectionArgs, String sortOrder) {
        try {
            return contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection != null ? projection : new String[]{
                    CallLog.Calls.NUMBER, 
                    CallLog.Calls.TYPE, 
                    CallLog.Calls.DATE, 
                    CallLog.Calls.DURATION
                },
                selection,
                selectionArgs,
                sortOrder != null ? sortOrder : CallLog.Calls.DATE + " DESC"
            );
        } catch (Exception e) {
            e.printStackTrace();
            // Return empty cursor on error
            return new MatrixCursor(new String[]{"number", "type", "date", "duration"});
        }
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        int match = uriMatcher.match(uri);
        switch (match) {
            case SMS:
                return "vnd.android.cursor.dir/sms";
            case CALLS:
                return "vnd.android.cursor.dir/calls";
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        // This provider is read-only
        throw new UnsupportedOperationException("Insert not supported");
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        // This provider is read-only
        throw new UnsupportedOperationException("Delete not supported");
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection,
                     @Nullable String[] selectionArgs) {
        // This provider is read-only
        throw new UnsupportedOperationException("Update not supported");
    }
}