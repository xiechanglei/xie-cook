package com.xiechanglei.xie_cook.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.ShoppingItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Units;

import java.util.ArrayList;
import java.util.List;

public class ShoppingRepo {

    public static List<ShoppingItem> list(Context ctx) {
        List<ShoppingItem> out = new ArrayList<>();
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,name,amount,category,emoji,source,checked,created_at FROM shopping ORDER BY checked ASC, created_at DESC", null);
        while (c.moveToNext()) {
            ShoppingItem s = new ShoppingItem();
            s.id = c.getLong(0);
            s.name = safe(c.getString(1));
            s.amount = safe(c.getString(2));
            s.category = safe(c.getString(3));
            s.emoji = safe(c.getString(4));
            s.source = safe(c.getString(5));
            s.checked = c.getInt(6) == 1;
            s.createdAt = c.getLong(7);
            out.add(s);
        }
        c.close();
        return out;
    }

    /** 添加一项；若清单里已有同名未购项则合并数量与来源，避免重复 */
    public static long addOrMerge(Context ctx, ShoppingItem item) {
        SQLiteDatabase db = DbHelper.get(ctx).getWritableDatabase();
        Cursor c = db.rawQuery("SELECT id,amount,source FROM shopping WHERE checked=0 AND name=?",
                new String[]{item.name});
        long id = -1;
        if (c.moveToFirst()) {
            id = c.getLong(0);
            String oldAmount = safe(c.getString(1));
            String oldSource = safe(c.getString(2));
            ContentValues v = new ContentValues();
            if (oldAmount.isEmpty() && item.amount != null && !item.amount.isEmpty()) {
                v.put("amount", item.amount);
            }
            if (item.source != null && !item.source.isEmpty() && !oldSource.contains(item.source)) {
                v.put("source", oldSource.isEmpty() ? item.source : oldSource + "、" + item.source);
            }
            if (v.size() > 0) db.update("shopping", v, "id=?", new String[]{String.valueOf(id)});
            c.close();
            return id;
        }
        c.close();
        ContentValues v = new ContentValues();
        v.put("name", item.name);
        v.put("amount", item.amount == null ? "" : item.amount);
        v.put("category", item.category);
        v.put("emoji", item.emoji);
        v.put("source", item.source == null ? "" : item.source);
        v.put("checked", 0);
        v.put("created_at", System.currentTimeMillis());
        return db.insert("shopping", null, v);
    }

    public static void setChecked(Context ctx, long id, boolean checked) {
        ContentValues v = new ContentValues();
        v.put("checked", checked ? 1 : 0);
        DbHelper.get(ctx).getWritableDatabase().update("shopping", v, "id=?", new String[]{String.valueOf(id)});
    }

    public static void delete(Context ctx, long id) {
        DbHelper.get(ctx).getWritableDatabase().delete("shopping", "id=?", new String[]{String.valueOf(id)});
    }

    public static int deleteChecked(Context ctx) {
        return DbHelper.get(ctx).getWritableDatabase().delete("shopping", "checked=1", null);
    }

    public static int pendingCount(Context ctx) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery("SELECT COUNT(*) FROM shopping WHERE checked=0", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public static int checkedCount(Context ctx) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery("SELECT COUNT(*) FROM shopping WHERE checked=1", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    /** 把已勾选的采购项一键入库为储备，自动带上词典里的储藏方式、保质期和营养信息 */
    public static int moveCheckedToStock(Context ctx) {
        List<ShoppingItem> items = list(ctx);
        int moved = 0;
        for (ShoppingItem s : items) {
            if (!s.checked) continue;
            if (moveToStock(ctx, s) != null) moved++;
        }
        return moved;
    }

    /**
     * 单个采购项直接入库为储备，并从采购清单中移除。
     * 批次规则：同一天内同名同单位再次入库会并到同一批次累加数量；
     * 不同日期则新建一条储备批次，各自保留自己的购买日期与保质期，到期提醒不会互相干扰。
     * 返回本次入库对应的储备条目（失败返回 null）。
     */
    public static StockItem moveToStock(Context ctx, ShoppingItem s) {
        if (ctx == null || s == null) return null;
        DictItem d = DictRepo.find(ctx, s.name);
        StockItem st = new StockItem();
        st.name = d != null ? d.name : s.name;
        st.kind = (d != null ? "调味料".equals(d.category) : "调味料".equals(s.category))
                ? StockItem.KIND_SEASONING : StockItem.KIND_INGREDIENT;
        st.emoji = d != null ? d.emoji : (s.emoji.isEmpty() || s.emoji.equals("🛒") ? "🍽️" : s.emoji);
        st.category = d != null ? d.category : (s.category.isEmpty() ? "其他" : s.category);
        st.storage = d != null ? d.storage : "冷藏";
        st.shelfDays = d != null ? d.shelfDays : 7;
        st.nutrients = d != null ? d.nutrientText() : "";
        Units.Parsed p = Units.parse(s.amount);
        if (p.value > 0) {
            st.amount = p.value;
            st.unit = p.unit.isEmpty() ? (d != null ? d.unit : "份") : p.unit;
        } else {
            st.amount = 1;
            st.unit = d != null ? d.unit : (s.amount.isEmpty() ? "份" : s.amount);
        }
        st.purchaseDate = System.currentTimeMillis();
        // 没有词典记录的自定义食材沉淀进用户词典，下次自动带入储藏方式
        if (d == null) {
            DictItem nd = new DictItem();
            nd.name = s.name;
            nd.emoji = st.emoji;
            nd.category = st.category;
            nd.unit = st.unit;
            nd.storage = st.storage;
            nd.shelfDays = st.shelfDays;
            DictRepo.saveUser(ctx, nd);
        }
        StockItem exist = findSameDayBatch(ctx, st);
        StockItem result;
        if (exist != null) {
            // 同一天同一批：累加数量，保留该批次原有的购买日期与保质期
            exist.amount += st.amount;
            if (exist.nutrients.isEmpty()) exist.nutrients = st.nutrients;
            if (exist.storage.isEmpty()) exist.storage = st.storage;
            StockRepo.save(ctx, exist);
            result = exist;
        } else {
            // 跨天或首次入库：独立成批，保留新的购买日期与词典保质期
            StockRepo.save(ctx, st);
            result = st;
        }
        delete(ctx, s.id);
        return result;
    }

    /** 在储备里找同一天、同名、同单位的那一批（单位不同或日期不同都不合并） */
    private static StockItem findSameDayBatch(Context ctx, StockItem incoming) {
        String targetName = DictRepo.canonical(incoming.name);
        String targetUnit = Units.normUnit(incoming.unit);
        for (StockItem s : StockRepo.list(ctx, incoming.kind)) {
            if (!DictRepo.canonical(s.name).equals(targetName)) continue;
            if (!Units.normUnit(s.unit).equals(targetUnit)) continue;
            if (DateUtil.sameDay(s.purchaseDate, incoming.purchaseDate)) return s;
        }
        return null;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
