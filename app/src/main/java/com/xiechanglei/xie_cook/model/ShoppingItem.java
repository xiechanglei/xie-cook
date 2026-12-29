package com.xiechanglei.xie_cook.model;

/** 采购清单中的一项 */
public class ShoppingItem {
    public long id;
    public String name = "";
    public String amount = "";
    public String category = "其他";
    public String emoji = "🛒";
    public String source = "";
    public boolean checked;
    public long createdAt = System.currentTimeMillis();
}
