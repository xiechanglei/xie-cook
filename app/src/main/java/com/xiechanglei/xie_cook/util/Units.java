package com.xiechanglei.xie_cook.util;

import com.xiechanglei.xie_cook.model.DictItem;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 数量 / 单位解析与换算 */
public class Units {
    private static final Pattern NUM = Pattern.compile("(\\d+(?:\\.\\d+)?)");

    public static class Parsed {
        public double value;
        public String unit;

        public Parsed(double value, String unit) {
            this.value = value;
            this.unit = unit;
        }
    }

    /** 从 "200g" / "2 个" / "适量" 中解析数值和单位 */
    public static Parsed parse(String text) {
        if (text == null) return new Parsed(0, "");
        String t = text.trim();
        Matcher m = NUM.matcher(t);
        if (!m.find()) return new Parsed(0, t);
        double v = 0;
        try {
            v = Double.parseDouble(m.group(1));
        } catch (NumberFormatException ignored) {
        }
        String rest = t.substring(m.end()).trim();
        return new Parsed(v, rest);
    }

    public static String fmt(double v) {
        long r = Math.round(v);
        if (Math.abs(v - r) < 0.05) return String.valueOf(r);
        return String.valueOf(Math.round(v * 10) / 10.0);
    }

    public static String normUnit(String u) {
        if (u == null) return "";
        String s = u.trim().toLowerCase();
        switch (s) {
            case "g":
            case "克":
                return "g";
            case "kg":
            case "千克":
            case "公斤":
                return "kg";
            case "斤":
                return "斤";
            case "两":
                return "两";
            case "ml":
            case "毫升":
                return "ml";
            case "l":
            case "升":
                return "l";
            default:
                return s;
        }
    }

    /** 将数量换算为克（无法换算时返回 0） */
    public static double toGrams(double amount, String unit, DictItem dict) {
        if (amount <= 0) return 0;
        String u = normUnit(unit);
        switch (u) {
            case "g":
            case "ml":
                return amount;
            case "kg":
            case "l":
                return amount * 1000;
            case "斤":
                return amount * 500;
            case "两":
                return amount * 50;
            default:
                if (u.isEmpty()) return amount;
                if (dict != null && dict.pieceWeight > 0) return amount * dict.pieceWeight;
                return 0;
        }
    }

    /** 根据菜谱里的一条用量文本换算为克 */
    public static double textToGrams(String amountText, DictItem dict) {
        Parsed p = parse(amountText);
        if (p.value <= 0) return 0;
        if (p.unit.isEmpty() && dict != null) {
            // 只有数字没有单位：若词典单品有克重则按个数算，否则按克算
            if (dict.pieceWeight > 0) return p.value * dict.pieceWeight;
            return p.value;
        }
        return toGrams(p.value, p.unit, dict);
    }

    /** 把还差多少克格式化成贴合菜谱用量的友好文本 */
    public static String formatRemaining(double remainingG, String requiredAmountText, DictItem dict) {
        if (remainingG <= 0) return "";
        Parsed p = parse(requiredAmountText);
        String u = normUnit(p.unit);
        if (u.equals("kg")) return fmt(remainingG / 1000.0) + "kg";
        if (u.equals("斤")) return fmt(remainingG / 500.0) + "斤";
        if (u.equals("g") || u.equals("ml") || u.equals("l")) {
            return fmt(Math.ceil(remainingG)) + (u.equals("ml") ? "ml" : "g");
        }
        if (dict != null && dict.pieceWeight > 0) {
            double pieces = Math.ceil(remainingG / dict.pieceWeight - 0.001);
            String unit = p.unit.isEmpty() ? dict.unit : p.unit;
            return fmt(Math.max(1, pieces)) + unit;
        }
        return fmt(Math.ceil(remainingG)) + "g";
    }
}
