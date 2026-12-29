package com.xiechanglei.xie_cook.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.xiechanglei.xie_cook.model.StockItem;

import java.util.ArrayList;
import java.util.List;

public class StockRepo {

    public static List<StockItem> list(Context ctx, int kind) {
        List<StockItem> out = new ArrayList<>();
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,kind,name,emoji,photo,category,amount,unit,storage,purchase_date,shelf_days,nutrients,note,updated_at " +
                        "FROM stock WHERE kind=? ORDER BY (purchase_date + shelf_days * 86400000) ASC", new String[]{String.valueOf(kind)});
        while (c.moveToNext()) out.add(read(c));
        c.close();
        return out;
    }

    public static List<StockItem> listAll(Context ctx) {
        List<StockItem> out = new ArrayList<>();
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,kind,name,emoji,photo,category,amount,unit,storage,purchase_date,shelf_days,nutrients,note,updated_at " +
                        "FROM stock ORDER BY (purchase_date + shelf_days * 86400000) ASC", null);
        while (c.moveToNext()) out.add(read(c));
        c.close();
        return out;
    }

    public static StockItem get(Context ctx, long id) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,kind,name,emoji,photo,category,amount,unit,storage,purchase_date,shelf_days,nutrients,note,updated_at " +
                        "FROM stock WHERE id=?", new String[]{String.valueOf(id)});
        StockItem item = c.moveToFirst() ? read(c) : null;
        c.close();
        return item;
    }

    public static long save(Context ctx, StockItem it) {
        SQLiteDatabase db = DbHelper.get(ctx).getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("kind", it.kind);
        v.put("name", it.name);
        v.put("emoji", it.emoji);
        v.put("photo", it.photo);
        v.put("category", it.category);
        v.put("amount", it.amount);
        v.put("unit", it.unit);
        v.put("storage", it.storage);
        v.put("purchase_date", it.purchaseDate);
        v.put("shelf_days", it.shelfDays);
        v.put("nutrients", it.nutrients);
        v.put("note", it.note);
        v.put("updated_at", System.currentTimeMillis());
        if (it.id > 0) {
            db.update("stock", v, "id=?", new String[]{String.valueOf(it.id)});
            return it.id;
        }
        it.id = db.insert("stock", null, v);
        return it.id;
    }

    public static void delete(Context ctx, long id) {
        DbHelper.get(ctx).getWritableDatabase().delete("stock", "id=?", new String[]{String.valueOf(id)});
    }

    /**
     * 用掉某个批次的指定数量：只扣当前批次，扣到 0 及以下时直接删除该批次，
     * 部分扣减仅改数量，保留购买日期和保质期不变。
     * 返回扣减后的剩余数量（0 表示已用完并删除；-1 表示参数无效或条目不存在）。
     */
    public static double consume(Context ctx, long id, double qty) {
        if (ctx == null || qty <= 0) return -1;
        StockItem cur = get(ctx, id);
        if (cur == null) return -1;
        double left = cur.amount - qty;
        if (left <= 0.0001) {
            delete(ctx, id);
            return 0;
        }
        cur.amount = left;
        save(ctx, cur);
        return left;
    }

    public static int count(Context ctx, int kind) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM stock WHERE kind=?", new String[]{String.valueOf(kind)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public static StockItem findByName(Context ctx, String name, int kind) {
        for (StockItem s : list(ctx, kind)) {
            if (DictRepo.canonical(s.name).equals(DictRepo.canonical(name))) return s;
        }
        return null;
    }

    private static StockItem read(Cursor c) {
        StockItem s = new StockItem();
        s.id = c.getLong(0);
        s.kind = c.getInt(1);
        s.name = safe(c.getString(2));
        s.emoji = safe(c.getString(3));
        s.photo = safe(c.getString(4));
        s.category = safe(c.getString(5));
        s.amount = c.getDouble(6);
        s.unit = safe(c.getString(7));
        s.storage = safe(c.getString(8));
        s.purchaseDate = c.getLong(9);
        s.shelfDays = c.getInt(10);
        s.nutrients = safe(c.getString(11));
        s.note = safe(c.getString(12));
        s.updatedAt = c.getLong(13);
        return s;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
