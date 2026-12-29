package com.xiechanglei.xie_cook.data;

import android.content.Context;

import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Units;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 储备 × 菜谱的联动核心：
 * 1. 分析一道菜在当前储备下能不能做、缺什么；
 * 2. 根据多道菜自动算出需要采购的食材（自动扣减家里已有的储备）。
 */
public class Recommender {

    public static class Match {
        public List<Recipe.Line> missingIngredients = new ArrayList<>();
        public List<String> missingSeasonings = new ArrayList<>();
        public int total;
        public int matched;
        public int expiringUsed;

        public boolean canCook() {
            return missingIngredients.isEmpty();
        }

        public int percent() {
            if (total == 0) return 100;
            return Math.min(100, matched * 100 / total);
        }

        public String missingSummary() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < missingIngredients.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(missingIngredients.get(i).name);
            }
            return sb.toString();
        }
    }

    public static class NeedItem {
        public String name = "";
        public String amount = "";
        public String category = "其他";
        public String emoji = "🛒";
        public String reason = "";
        public String source = "";
        public boolean selected = true;
    }

    /** 分析一道菜在当前储备下的完成度 */
    public static Match analyze(Context ctx, Recipe r, List<StockItem> stock) {
        Match m = new Match();
        m.total = r.ingredients.size();
        for (Recipe.Line line : r.ingredients) {
            DictItem d = DictRepo.find(ctx, line.name);
            StockItem si = findBest(stock, line.name, StockItem.KIND_INGREDIENT);
            if (si == null) {
                m.missingIngredients.add(new Recipe.Line(line.name, line.amount));
                continue;
            }
            double reqG = Units.textToGrams(line.amount, d);
            double haveG = Units.toGrams(si.amount, si.unit, d);
            if (reqG > 0 && haveG > 0 && haveG + 0.001 < reqG) {
                double remain = reqG - haveG;
                m.missingIngredients.add(new Recipe.Line(line.name, Units.formatRemaining(remain, line.amount, d)));
            } else {
                m.matched++;
                if (si.daysLeft() <= 5) m.expiringUsed++;
            }
        }
        for (Recipe.Line line : r.seasonings) {
            StockItem si = findBest(stock, line.name, StockItem.KIND_SEASONING);
            if (si == null) m.missingSeasonings.add(line.name);
            else if (si.daysLeft() <= 5) m.expiringUsed++;
        }
        return m;
    }

    /** 在储备里找最匹配的食材（精确优先，支持别名与包含匹配） */
    public static StockItem findBest(List<StockItem> stock, String name, int preferKind) {
        String target = DictRepo.canonical(name);
        if (target.isEmpty()) return null;
        for (StockItem s : stock) {
            if (s.kind == preferKind && DictRepo.canonical(s.name).equals(target)) return s;
        }
        for (StockItem s : stock) {
            if (DictRepo.canonical(s.name).equals(target)) return s;
        }
        if (target.length() >= 2) {
            StockItem best = null;
            for (StockItem s : stock) {
                String sn = DictRepo.canonical(s.name);
                if (sn.length() >= 2 && (sn.contains(target) || target.contains(sn))) {
                    if (best == null || Math.abs(sn.length() - target.length()) < Math.abs(DictRepo.canonical(best.name).length() - target.length())) {
                        best = s;
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    /** 按到期时间排序（最紧急的在前），已过期排最前 */
    public static List<StockItem> sortedByExpiry(List<StockItem> items) {
        List<StockItem> out = new ArrayList<>(items);
        out.sort((a, b) -> Integer.compare(a.daysLeft(), b.daysLeft()));
        return out;
    }

    /** 快过期 / 已过期的储备（默认 5 天内） */
    public static List<StockItem> expiring(List<StockItem> items, int days) {
        List<StockItem> out = new ArrayList<>();
        for (StockItem s : items) {
            if (s.daysLeft() <= days) out.add(s);
        }
        out.sort((a, b) -> Integer.compare(a.daysLeft(), b.daysLeft()));
        return out;
    }

    /**
     * 根据选中的菜谱 + 当前储备，生成需要采购的清单。
     * 家里已有且份量足够的自动忽略，份量不足的自动算出还差多少。
     */
    public static List<NeedItem> generateNeeds(Context ctx, List<Recipe> recipes, List<StockItem> stock) {
        Map<String, NeedItem> map = new LinkedHashMap<>();
        for (Recipe r : recipes) {
            for (Recipe.Line line : r.ingredients) {
                collectNeed(ctx, r.title, line, StockItem.KIND_INGREDIENT, stock, map);
            }
            for (Recipe.Line line : r.seasonings) {
                collectNeed(ctx, r.title, line, StockItem.KIND_SEASONING, stock, map);
            }
        }
        return new ArrayList<>(map.values());
    }

    private static void collectNeed(Context ctx, String recipeTitle, Recipe.Line line, int kind,
                                    List<StockItem> stock, Map<String, NeedItem> map) {
        if (line.name == null || line.name.trim().isEmpty()) return;
        DictItem d = DictRepo.find(ctx, line.name);
        String name = d != null ? d.name : DictRepo.canonical(line.name);
        StockItem si = findBest(stock, line.name, kind);
        String amountText;
        String reason;
        if (si != null) {
            double reqG = Units.textToGrams(line.amount, d);
            double haveG = Units.toGrams(si.amount, si.unit, d);
            if (reqG > 0 && haveG > 0 && haveG + 0.001 < reqG) {
                amountText = Units.formatRemaining(reqG - haveG, line.amount, d);
                reason = "储备还差 " + amountText;
            } else {
                return; // 储备足够，不用买
            }
        } else {
            amountText = line.amount == null ? "" : line.amount;
            reason = kind == StockItem.KIND_SEASONING ? "调味料未备" : "储备里没有";
        }
        String key = name + "#" + kind;
        NeedItem exist = map.get(key);
        if (exist != null) {
            if (!exist.source.contains(recipeTitle)) exist.source = exist.source + "、" + recipeTitle;
            if (reason.equals("储备里没有") || reason.equals("调味料未备")) exist.reason = reason;
            return;
        }
        NeedItem n = new NeedItem();
        n.name = name;
        n.amount = amountText;
        n.reason = reason;
        n.source = recipeTitle;
        n.category = d != null ? d.category : (kind == StockItem.KIND_SEASONING ? "调味料" : "其他");
        n.emoji = d != null ? d.emoji : (kind == StockItem.KIND_SEASONING ? "🧂" : "🛒");
        map.put(key, n);
    }
}
