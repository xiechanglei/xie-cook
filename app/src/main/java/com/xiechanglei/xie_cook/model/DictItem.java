package com.xiechanglei.xie_cook.model;

/** 食材/调味料词典条目（每100克营养数据） */
public class DictItem {
    public String name = "";
    public String emoji = "🍽️";
    public String category = "其他";
    public String unit = "克";
    public String storage = "冷藏";
    public String micro = "";
    public double kcal, protein, fat, carb, fiber;
    /** 每个/每只的估算克重，用于按个数换算营养和库存 */
    public double pieceWeight;
    public int shelfDays = 7;
    public boolean builtin;

    public DictItem() {
    }

    public DictItem(String name, String emoji, String category, String unit, String storage, int shelfDays,
                    double kcal, double protein, double fat, double carb, double fiber, String micro, double pieceWeight) {
        this.name = name;
        this.emoji = emoji;
        this.category = category;
        this.unit = unit;
        this.storage = storage;
        this.shelfDays = shelfDays;
        this.kcal = kcal;
        this.protein = protein;
        this.fat = fat;
        this.carb = carb;
        this.fiber = fiber;
        this.micro = micro;
        this.pieceWeight = pieceWeight;
    }

    public boolean hasNutrition() {
        return kcal > 0 || protein > 0 || fat > 0 || carb > 0 || fiber > 0 || (micro != null && !micro.isEmpty());
    }

    public String nutrientText() {
        StringBuilder sb = new StringBuilder();
        if (kcal > 0) sb.append("热量 ").append((int) Math.round(kcal)).append("千卡");
        if (protein > 0) sb.append(sb.length() > 0 ? " · " : "").append("蛋白质 ").append(trim(protein)).append("g");
        if (fat > 0) sb.append(sb.length() > 0 ? " · " : "").append("脂肪 ").append(trim(fat)).append("g");
        if (carb > 0) sb.append(sb.length() > 0 ? " · " : "").append("碳水 ").append(trim(carb)).append("g");
        if (fiber > 0) sb.append(sb.length() > 0 ? " · " : "").append("膳食纤维 ").append(trim(fiber)).append("g");
        if (micro != null && !micro.trim().isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(micro.trim());
        }
        if (sb.length() == 0) sb.append("暂无营养数据");
        return sb.toString();
    }

    private static String trim(double v) {
        if (Math.abs(v - Math.round(v)) < 0.05) return String.valueOf(Math.round(v));
        return String.valueOf(Math.round(v * 10) / 10.0);
    }
}
