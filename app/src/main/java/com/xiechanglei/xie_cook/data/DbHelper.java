package com.xiechanglei.xie_cook.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DbHelper extends SQLiteOpenHelper {
    private static final String NAME = "xiecook.db";
    private static final int VERSION = 2;
    private static DbHelper instance;

    public static synchronized DbHelper get(Context ctx) {
        if (instance == null) instance = new DbHelper(ctx.getApplicationContext());
        return instance;
    }

    private DbHelper(Context ctx) {
        super(ctx, NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createAll(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // 保留已有数据，仅补充照片字段
            try {
                db.execSQL("ALTER TABLE stock ADD COLUMN photo TEXT");
            } catch (Exception ignored) {
            }
        }
    }

    private void createAll(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE stock(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind INTEGER NOT NULL DEFAULT 0," +
                "name TEXT NOT NULL," +
                "emoji TEXT," +
                "photo TEXT," +
                "category TEXT," +
                "amount REAL DEFAULT 1," +
                "unit TEXT," +
                "storage TEXT," +
                "purchase_date INTEGER," +
                "shelf_days INTEGER DEFAULT 7," +
                "nutrients TEXT," +
                "note TEXT," +
                "updated_at INTEGER)");
        db.execSQL("CREATE TABLE dict_user(" +
                "name TEXT PRIMARY KEY," +
                "emoji TEXT," +
                "category TEXT," +
                "unit TEXT," +
                "storage TEXT," +
                "shelf_days INTEGER," +
                "kcal REAL," +
                "protein REAL," +
                "fat REAL," +
                "carb REAL," +
                "fiber REAL," +
                "micro TEXT," +
                "piece_weight REAL," +
                "updated_at INTEGER)");
        db.execSQL("CREATE TABLE recipe(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT," +
                "description TEXT," +
                "cover TEXT," +
                "servings TEXT," +
                "duration INTEGER," +
                "difficulty TEXT," +
                "ingredients TEXT," +
                "seasonings TEXT," +
                "steps TEXT," +
                "nutrition TEXT," +
                "tips TEXT," +
                "created_at INTEGER," +
                "updated_at INTEGER)");
        db.execSQL("CREATE TABLE shopping(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT," +
                "amount TEXT," +
                "category TEXT," +
                "emoji TEXT," +
                "source TEXT," +
                "checked INTEGER DEFAULT 0," +
                "created_at INTEGER)");
    }
}
