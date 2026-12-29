package com.xiechanglei.xie_cook;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.ui.RecipeAdapter;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 今天吃什么：轮盘决定 + 现在能做 / 差一点点 + 临期优先 */
public class WhatToCookActivity extends AppCompatActivity {
    private final RecipeAdapter canCookAdapter = new RecipeAdapter();
    private final RecipeAdapter almostAdapter = new RecipeAdapter();
    private final List<Recipe> canCookList = new ArrayList<>();
    private final List<Recipe> almostList = new ArrayList<>();
    private final Map<Long, Recommender.Match> matches = new HashMap<>();
    private List<Recipe> allRecipes = new ArrayList<>();

    private TextView tvRouletteDish, tvRouletteSub, tvRouletteEmoji, tvCanCookCount;
    private MaterialButton btnRoll;
    private View cardRoulette, sectionExpiring, canCookEmptyBox, sectionAlmost, layoutNoRecipes;
    private LinearLayout llExpiringChips;
    private RecyclerView rvCanCook, rvAlmost;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean rolling = false;
    private Recipe picked;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_what_to_cook);
        Ui.edgeToEdge(this);
        Ui.applyTopInset(findViewById(R.id.topBar));

        tvRouletteDish = findViewById(R.id.tvRouletteDish);
        tvRouletteSub = findViewById(R.id.tvRouletteSub);
        tvRouletteEmoji = findViewById(R.id.tvRouletteEmoji);
        tvCanCookCount = findViewById(R.id.tvCanCookCount);
        btnRoll = findViewById(R.id.btnRoll);
        cardRoulette = findViewById(R.id.cardRoulette);
        sectionExpiring = findViewById(R.id.sectionExpiring);
        canCookEmptyBox = findViewById(R.id.canCookEmptyBox);
        sectionAlmost = findViewById(R.id.sectionAlmost);
        layoutNoRecipes = findViewById(R.id.layoutNoRecipes);
        llExpiringChips = findViewById(R.id.llExpiringChips);
        rvCanCook = findViewById(R.id.rvCanCook);
        rvAlmost = findViewById(R.id.rvAlmost);

        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
        Ui.pressScale(back);

        Ui.pressScale(cardRoulette);
        cardRoulette.setOnClickListener(v -> {
            if (!rolling && picked != null) openRecipe(picked);
        });
        btnRoll.setOnClickListener(v -> roll());
        findViewById(R.id.btnGoShopping).setOnClickListener(v ->
                startActivity(new Intent(this, ShoppingGenerateActivity.class)));
        findViewById(R.id.btnNoRecipesNew).setOnClickListener(v ->
                startActivity(new Intent(this, AddEditRecipeActivity.class)));

        setupList(rvCanCook, canCookAdapter);
        setupList(rvAlmost, almostAdapter);
    }

    private void setupList(RecyclerView rv, RecipeAdapter adapter) {
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(adapter);
        adapter.setListener(new RecipeAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe r) {
                openRecipe(r);
            }

            @Override
            public void onRecipeLongClick(Recipe r) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    @Override
    protected void onPause() {
        super.onPause();
        rolling = false;
        handler.removeCallbacksAndMessages(null);
    }

    private void loadData() {
        allRecipes = RecipeRepo.list(this, "");
        List<StockItem> stock = StockRepo.listAll(this);
        matches.clear();
        canCookList.clear();
        almostList.clear();
        for (Recipe r : allRecipes) {
            Recommender.Match m = Recommender.analyze(this, r, stock);
            matches.put(r.id, m);
            if (m.canCook()) canCookList.add(r);
            else almostList.add(r);
        }
        canCookList.sort((a, b) -> {
            int c = Integer.compare(matches.get(b.id).expiringUsed, matches.get(a.id).expiringUsed);
            if (c != 0) return c;
            return Long.compare(b.id, a.id);
        });
        almostList.sort((a, b) -> {
            Recommender.Match ma = matches.get(a.id);
            Recommender.Match mb = matches.get(b.id);
            int c = Integer.compare(ma.missingIngredients.size(), mb.missingIngredients.size());
            if (c != 0) return c;
            c = Integer.compare(mb.percent(), ma.percent());
            if (c != 0) return c;
            return Long.compare(b.id, a.id);
        });

        List<Recipe> almostTop = almostList.size() > 6 ? almostList.subList(0, 6) : almostList;
        canCookAdapter.setData(canCookList, matches);
        almostAdapter.setData(new ArrayList<>(almostTop), matches);

        boolean noRecipes = allRecipes.isEmpty();
        layoutNoRecipes.setVisibility(noRecipes ? View.VISIBLE : View.GONE);
        rvCanCook.setVisibility(canCookList.isEmpty() ? View.GONE : View.VISIBLE);
        canCookEmptyBox.setVisibility(!noRecipes && canCookList.isEmpty() ? View.VISIBLE : View.GONE);
        tvCanCookCount.setText(canCookList.size() + " 道");
        sectionAlmost.setVisibility(almostTop.isEmpty() ? View.GONE : View.VISIBLE);

        // 临期食材
        List<StockItem> expiring = Recommender.expiring(stock, 5);
        llExpiringChips.removeAllViews();
        if (expiring.isEmpty()) {
            sectionExpiring.setVisibility(View.GONE);
        } else {
            sectionExpiring.setVisibility(View.VISIBLE);
            for (StockItem s : expiring) {
                TextView chip = new TextView(this);
                String name = s.name == null || s.name.isEmpty() ? "食材" : s.name;
                chip.setText((s.emoji == null ? "🥬" : s.emoji) + " " + name + " · " + DateUtil.daysLeftText(s.daysLeft()));
                chip.setTextSize(12);
                chip.setTextColor(0xFF1F7A50);
                chip.setBackgroundResource(R.drawable.bg_pill);
                int pl = Ui.dp(this, 10), pt = Ui.dp(this, 6);
                chip.setPadding(pl, pt, pl, pt);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = Ui.dp(this, 8);
                chip.setLayoutParams(lp);
                chip.setOnClickListener(v -> openRecipeByStockName(name));
                llExpiringChips.addView(chip);
            }
        }

        if (!rolling && picked == null) {
            if (noRecipes) {
                tvRouletteDish.setText("先写一道菜谱吧");
                tvRouletteSub.setText("有了菜谱和储备，就能帮你决定啦");
            } else if (!canCookList.isEmpty()) {
                tvRouletteDish.setText("点下面的按钮");
                tvRouletteSub.setText("现在有 " + canCookList.size() + " 道菜可以直接做");
            } else {
                tvRouletteDish.setText("点下面的按钮");
                tvRouletteSub.setText("已按储备匹配度排序推荐");
            }
            tvRouletteEmoji.setText("🎲");
        }
    }

    private void openRecipeByStockName(String name) {
        // 优先找能用上它的菜谱
        Recipe best = null;
        int bestScore = -1;
        for (Recipe r : allRecipes) {
            int score = 0;
            for (Recipe.Line l : r.ingredients) {
                if (l.name.contains(name) || name.contains(l.name)) {
                    score = 10;
                    if (matches.containsKey(r.id) && matches.get(r.id).canCook()) score += 5;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        if (best != null && bestScore > 0) openRecipe(best);
        else if (!canCookList.isEmpty()) openRecipe(canCookList.get(0));
    }

    private void openRecipe(Recipe r) {
        Intent i = new Intent(this, RecipeDetailActivity.class);
        i.putExtra(RecipeDetailActivity.EXTRA_ID, r.id);
        startActivity(i);
    }

    private void roll() {
        if (rolling) return;
        if (allRecipes.isEmpty()) {
            tvRouletteDish.setText("先写一道菜谱吧");
            tvRouletteSub.setText("有了菜谱和储备，就能帮你决定啦");
            return;
        }
        List<Recipe> pool = new ArrayList<>();
        if (!canCookList.isEmpty()) pool.addAll(canCookList);
        else pool.addAll(almostList);
        int poolSize = Math.min(pool.size(), 6);
        final List<Recipe> candidates = new ArrayList<>(pool.subList(0, poolSize));

        rolling = true;
        picked = null;
        btnRoll.setEnabled(false);
        tvRouletteSub.setText("正在翻菜谱…");

        final Runnable[] holder = new Runnable[1];
        final int[] step = {0};
        holder[0] = new Runnable() {
            @Override
            public void run() {
                if (!rolling) return;
                if (step[0] >= 18) {
                    Recipe finalPick = candidates.get((int) (Math.random() * Math.min(candidates.size(), 3)));
                    picked = finalPick;
                    tvRouletteDish.setText(finalPick.title);
                    tvRouletteEmoji.setText(emojiFor(finalPick));
                    tvRouletteSub.setText("就决定是你了！点卡片查看做法 👉");
                    Anim.pop(tvRouletteEmoji);
                    Anim.wiggle(tvRouletteDish);
                    rolling = false;
                    btnRoll.setEnabled(true);
                    btnRoll.setText("换一道 🎲");
                    return;
                }
                Recipe r = candidates.get((int) (Math.random() * candidates.size()));
                tvRouletteDish.setText(r.title);
                tvRouletteEmoji.setText(emojiFor(r));
                tvRouletteDish.setAlpha(0.35f);
                tvRouletteDish.animate().alpha(1f).setDuration(90).start();
                step[0]++;
                handler.postDelayed(holder[0], 50L + step[0] * 11L);
            }
        };
        handler.post(holder[0]);
    }

    private String emojiFor(Recipe r) {
        if (r.ingredients != null && !r.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(this, r.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }
}
