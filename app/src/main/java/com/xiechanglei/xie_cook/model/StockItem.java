package com.xiechanglei.xie_cook.model;

import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Units;

/** 家里储备的一件食材或调味料 */
public class StockItem {
    public static final int KIND_INGREDIENT = 0;
    public static final int KIND_SEASONING = 1;

    public long id;
    public int kind = KIND_INGREDIENT;
    public String name = "";
    public String emoji = "🍽️";
    public String photo = "";
    public String category = "其他";
    public double amount = 1;
    public String unit = "个";
    public String storage = "冷藏";
    public long purchaseDate = System.currentTimeMillis();
    public int shelfDays = 7;
    public String nutrients = "";
    public String note = "";
    public long updatedAt = System.currentTimeMillis();

    public long expiryDate() {
        return purchaseDate + shelfDays * DateUtil.DAY;
    }

    /** 距离过期还有几天，负数表示已过期 */
    public int daysLeft() {
        return DateUtil.daysLeft(expiryDate());
    }

    public int freshnessPercent() {
        return DateUtil.freshnessPercent(purchaseDate, shelfDays);
    }

    public String amountText() {
        return Units.fmt(amount) + " " + unit;
    }
}
