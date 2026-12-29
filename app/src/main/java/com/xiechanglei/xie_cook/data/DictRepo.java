package com.xiechanglei.xie_cook.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.xiechanglei.xie_cook.model.DictItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 词典仓库：内置词典 + 用户沉淀词典（用户改过的营养/储藏信息、自定义食材都会存进 dict_user，
 * 下次录入同名食材时自动带入，不用重复填写）。
 */
public class DictRepo {
    private static List<DictItem> cache;

    public static synchronized void invalidate() {
        cache = null;
    }

    public static String canonical(String name) {
        if (name == null) return "";
        String n = name.trim();
        switch (n) {
            case "西红柿":
            case "洋柿子":
                return "番茄";
            case "马铃薯":
                return "土豆";
            case "包菜":
            case "圆白菜":
            case "莲花白":
                return "卷心菜";
            case "蒜头":
                return "大蒜";
            case "青葱":
            case "香葱":
                return "小葱";
            case "苞米":
                return "玉米";
            case "番薯":
            case "地瓜":
                return "红薯";
            default:
                return n;
        }
    }

    public static synchronized List<DictItem> all(Context ctx) {
        if (cache != null) return new ArrayList<>(cache);
        Map<String, DictItem> map = new LinkedHashMap<>();
        for (DictItem d : IngredientLibrary.all()) {
            map.put(d.name, copy(d, true));
        }
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT name,emoji,category,unit,storage,shelf_days,kcal,protein,fat,carb,fiber,micro,piece_weight FROM dict_user", null);
        while (c.moveToNext()) {
            DictItem u = new DictItem();
            u.name = str(c.getString(0));
            u.emoji = str(c.getString(1));
            u.category = str(c.getString(2));
            u.unit = str(c.getString(3));
            u.storage = str(c.getString(4));
            u.shelfDays = c.getInt(5);
            u.kcal = c.getDouble(6);
            u.protein = c.getDouble(7);
            u.fat = c.getDouble(8);
            u.carb = c.getDouble(9);
            u.fiber = c.getDouble(10);
            u.micro = str(c.getString(11));
            u.pieceWeight = c.getDouble(12);
            DictItem base = map.get(u.name);
            u.builtin = base != null;
            if (base != null) {
                // 用户没填的字段用内置值补全
                if (u.emoji.isEmpty()) u.emoji = base.emoji;
                if (u.category.isEmpty()) u.category = base.category;
                if (u.unit.isEmpty()) u.unit = base.unit;
                if (u.storage.isEmpty()) u.storage = base.storage;
                if (u.shelfDays <= 0) u.shelfDays = base.shelfDays;
                if (u.pieceWeight <= 0) u.pieceWeight = base.pieceWeight;
                if (u.micro.isEmpty()) u.micro = base.micro;
            }
            map.put(u.name, u);
        }
        c.close();
        cache = new ArrayList<>(map.values());
        return new ArrayList<>(cache);
    }

    public static DictItem find(Context ctx, String name) {
        if (name == null) return null;
        String n = canonical(name);
        if (n.isEmpty()) return null;
        for (DictItem d : all(ctx)) {
            if (d.name.equals(n)) return d;
        }
        // 模糊：取最长的包含匹配，如输入 “西兰花” / “西兰花(半个)”
        DictItem best = null;
        for (DictItem d : all(ctx)) {
            if (n.contains(d.name) || d.name.contains(n)) {
                if (best == null || d.name.length() > best.name.length()) best = d;
            }
        }
        return best;
    }

    /** 用户录入/修改后把词典沉淀下来 */
    public static void saveUser(Context ctx, DictItem item) {
        if (item == null || item.name == null || item.name.trim().isEmpty()) return;
        SQLiteDatabase db = DbHelper.get(ctx).getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", item.name.trim());
        v.put("emoji", item.emoji);
        v.put("category", item.category);
        v.put("unit", item.unit);
        v.put("storage", item.storage);
        v.put("shelf_days", item.shelfDays);
        v.put("kcal", item.kcal);
        v.put("protein", item.protein);
        v.put("fat", item.fat);
        v.put("carb", item.carb);
        v.put("fiber", item.fiber);
        v.put("micro", item.micro);
        v.put("piece_weight", item.pieceWeight);
        v.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("dict_user", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        invalidate();
    }

    public static List<String> names(Context ctx) {
        List<String> out = new ArrayList<>();
        for (DictItem d : all(ctx)) out.add(d.name);
        return out;
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }

    private static DictItem copy(DictItem s, boolean builtin) {
        DictItem d = new DictItem(s.name, s.emoji, s.category, s.unit, s.storage, s.shelfDays,
                s.kcal, s.protein, s.fat, s.carb, s.fiber, s.micro, s.pieceWeight);
        d.builtin = builtin;
        return d;
    }
}
