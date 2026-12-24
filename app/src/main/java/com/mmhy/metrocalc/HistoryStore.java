package com.mmhy.metrocalc;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Local SQLite persistence for calculation history so entries survive app
 * restarts. Newest rows have the highest id; load order is ascending id so the
 * engine's in-memory list (oldest first) stays consistent with the database.
 */
public class HistoryStore extends SQLiteOpenHelper {

    private static final String DB_NAME = "metro_calc.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "history";
    /** Upper bound on stored entries; older rows are trimmed on insert. */
    private static final int MAX_ENTRIES = 200;

    public HistoryStore(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "entry TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }

    /** Appends one entry and trims the table to the most recent MAX_ENTRIES rows. */
    public void append(String entry) {
        SQLiteDatabase db = getWritableDatabase();
        db.insert(TABLE, null, row(entry));
        trim(db);
    }

    /** Replaces all stored entries (used on restore / bulk changes). */
    public void replaceAll(List<String> entries) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM " + TABLE);
            for (String entry : entries) {
                db.insert(TABLE, null, row(entry));
            }
            trim(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Returns stored entries oldest-first. */
    public List<String> loadAll() {
        List<String> entries = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(
                TABLE, new String[]{"entry"}, null, null, null, null, "_id ASC");
        try {
            while (cursor.moveToNext()) {
                entries.add(cursor.getString(0));
            }
        } finally {
            cursor.close();
        }
        return entries;
    }

    private void trim(SQLiteDatabase db) {
        db.execSQL("DELETE FROM " + TABLE + " WHERE _id NOT IN "
                + "(SELECT _id FROM " + TABLE + " ORDER BY _id DESC LIMIT " + MAX_ENTRIES + ")");
    }

    private static ContentValues row(String entry) {
        ContentValues values = new ContentValues();
        values.put("entry", entry);
        return values;
    }
}
