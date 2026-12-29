package com.xiechanglei.xie_cook.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.AddEditRecipeActivity;
import com.xiechanglei.xie_cook.AddEditStockActivity;
import com.xiechanglei.xie_cook.MainActivity;
import com.xiechanglei.xie_cook.PrivacyActivity;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.RecipeDetailActivity;
import com.xiechanglei.xie_cook.WhatToCookActivity;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.NamePrompt;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {
    private TextView tvHeroDish, tvHeroEmoji, tvHeroSub, tvStatStock, tvStatExpiring, tvStatRecipes;
    private View tvExpiringEmpty, layoutRecipesEmpty;
    private RecyclerView rvExpiring, rvSuggestions;
    private final ExpiringAdapter expiringAdapter = new ExpiringAdapter();
    private final RecipeAdapter recipeAdapter = new RecipeAdapter();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String[]> heroPool = new ArrayList<>();
    private int heroIndex = 0;
    private boolean cycling = false;
    private boolean firstLoad = true;

    private final Runnable cycleRunnable = new Runnable() {
        @Override
        public void run() {
            if (!cycling) return;
            cycleHero();
            handler.postDelayed(this, 2800);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        Ui.applyTopInset(v.findViewById(R.id.homeScroll));
        TextView tvGreeting = v.findViewById(R.id.tvGreeting);
        TextView tvDate = v.findViewById(R.id.tvDate);
        tvHeroDish = v.findViewById(R.id.tvHeroDish);
        tvHeroEmoji = v.findViewById(R.id.tvHeroEmoji);
        tvHeroSub = v.findViewById(R.id.tvHeroSub);
        tvStatStock = v.findViewById(R.id.tvStatStock);
        tvStatExpiring = v.findViewById(R.id.tvStatExpiring);
        tvStatRecipes = v.findViewById(R.id.tvStatRecipes);
        tvExpiringEmpty = v.findViewById(R.id.tvExpiringEmpty);
        layoutRecipesEmpty = v.findViewById(R.id.layoutRecipesEmpty);
        rvExpiring = v.findViewById(R.id.rvExpiring);
        rvSuggestions = v.findViewById(R.id.rvSuggestions);

        v.findViewById(R.id.tvAvatar).setOnClickListener(view ->
                NamePrompt.show(requireContext(), false, null));

        tvGreeting.setText(DateUtil.greeting() + " 👋");
        tvDate.setText(DateUtil.shortDate(System.currentTimeMillis()) + " " + DateUtil.weekDay() + " · 好好吃饭");

        View cardHero = v.findViewById(R.id.cardHero);
        View.OnClickListener goDecide = view -> startActivity(new Intent(requireContext(), WhatToCookActivity.class));
        cardHero.setOnClickListener(goDecide);
        v.findViewById(R.id.btnDecide).setOnClickListener(goDecide);
        Ui.pressScale(cardHero);

        v.findViewById(R.id.cardStatStock).setOnClickListener(view -> switchTab(MainActivity.TAB_STOCK));
        v.findViewById(R.id.cardStatExpiring).setOnClickListener(view -> switchTab(MainActivity.TAB_STOCK));
        v.findViewById(R.id.cardStatRecipes).setOnClickListener(view -> switchTab(MainActivity.TAB_RECIPES));
        v.findViewById(R.id.tvAllExpiring).setOnClickListener(view -> switchTab(MainActivity.TAB_STOCK));
        v.findViewById(R.id.btnQuickStock).setOnClickListener(view -> {
            Intent i = new Intent(requireContext(), AddEditStockActivity.class);
            i.putExtra(AddEditStockActivity.EXTRA_KIND, StockItem.KIND_INGREDIENT);
            startActivity(i);
        });
        View.OnClickListener newRecipe = view -> startActivity(new Intent(requireContext(), AddEditRecipeActivity.class));
        v.findViewById(R.id.btnQuickRecipe).setOnClickListener(newRecipe);
        v.findViewById(R.id.btnHomeNewRecipe).setOnClickListener(newRecipe);
        v.findViewById(R.id.tvPrivacy).setOnClickListener(view ->
                startActivity(new Intent(requireContext(), PrivacyActivity.class)));

        rvExpiring.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        rvExpiring.setAdapter(expiringAdapter);
        expiringAdapter.setListener(item -> openStock(item));

        rvSuggestions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSuggestions.setNestedScrollingEnabled(false);
        rvSuggestions.setAdapter(recipeAdapter);
        recipeAdapter.setListener(new RecipeAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe r) {
                openRecipe(r);
            }

            @Override
            public void onRecipeLongClick(Recipe r) {
            }
        });
    }

    private void switchTab(int tab) {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).switchTab(tab);
    }

    private void openStock(StockItem item) {
        Intent i = new Intent(requireContext(), AddEditStockActivity.class);
        i.putExtra(AddEditStockActivity.EXTRA_ID, item.id);
        i.putExtra(AddEditStockActivity.EXTRA_KIND, item.kind);
        startActivity(i);
    }

    private void openRecipe(Recipe r) {
        Intent i = new Intent(requireContext(), RecipeDetailActivity.class);
        i.putExtra(RecipeDetailActivity.EXTRA_ID, r.id);
        startActivity(i);
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
        startCycle();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopCycle();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            load();
            startCycle();
        } else {
            stopCycle();
        }
    }

    private void startCycle() {
        handler.removeCallbacks(cycleRunnable);
        cycling = true;
        if (heroPool.size() > 1) handler.postDelayed(cycleRunnable, 2800);
    }

    private void stopCycle() {
        cycling = false;
        handler.removeCallbacks(cycleRunnable);
    }

    private void load() {
        Context ctx = requireContext();
        List<StockItem> stock = StockRepo.listAll(ctx);
        List<Recipe> recipes = RecipeRepo.list(ctx, null);
        List<StockItem> expiring = Recommender.expiring(stock, 5);

        int expCount = expiring.size();
        if (firstLoad) {
            Anim.countUp(tvStatStock, stock.size());
            Anim.countUp(tvStatExpiring, expCount);
            Anim.countUp(tvStatRecipes, recipes.size());
            firstLoad = false;
        } else {
            tvStatStock.setText(String.valueOf(stock.size()));
            tvStatExpiring.setText(String.valueOf(expCount));
            tvStatRecipes.setText(String.valueOf(recipes.size()));
        }
        tvStatExpiring.setTextColor(expCount > 0 ? 0xFFFF8A3D : 0xFF12B76A);

        if (expiring.isEmpty()) {
            rvExpiring.setVisibility(View.GONE);
            tvExpiringEmpty.setVisibility(View.VISIBLE);
        } else {
            rvExpiring.setVisibility(View.VISIBLE);
            tvExpiringEmpty.setVisibility(View.GONE);
            expiringAdapter.setData(expiring.subList(0, Math.min(10, expiring.size())));
        }

        Map<Long, Recommender.Match> matchMap = new HashMap<>();
        for (Recipe r : recipes) matchMap.put(r.id, Recommender.analyze(ctx, r, stock));
        List<Recipe> sorted = new ArrayList<>(recipes);
        sorted.sort((a, b) -> {
            Recommender.Match ma = matchMap.get(a.id);
            Recommender.Match mb = matchMap.get(b.id);
            int c = Boolean.compare(mb.canCook(), ma.canCook());
            if (c != 0) return c;
            c = Integer.compare(mb.expiringUsed, ma.expiringUsed);
            if (c != 0) return c;
            c = Integer.compare(mb.percent(), ma.percent());
            if (c != 0) return c;
            return Long.compare(b.id, a.id);
        });
        List<Recipe> top = sorted.size() > 3 ? sorted.subList(0, 3) : sorted;
        recipeAdapter.setData(new ArrayList<>(top), matchMap);
        layoutRecipesEmpty.setVisibility(recipes.isEmpty() ? View.VISIBLE : View.GONE);
        rvSuggestions.setVisibility(recipes.isEmpty() ? View.GONE : View.VISIBLE);

        int canCook = 0;
        for (Recipe r : recipes) if (matchMap.get(r.id).canCook()) canCook++;
        if (recipes.isEmpty()) {
            tvHeroSub.setText("根据你的储备和菜谱智能推荐");
        } else if (canCook > 0) {
            tvHeroSub.setText("现在有 " + canCook + " 道菜可以直接做，点我决定");
        } else {
            tvHeroSub.setText("还差一点食材，点我看看怎么搭配");
        }

        heroPool.clear();
        for (Recipe r : top) heroPool.add(new String[]{recipeEmoji(ctx, r), r.title});
        if (heroPool.isEmpty()) {
            heroPool.add(new String[]{"🍅", "番茄炒蛋"});
            heroPool.add(new String[]{"🍜", "暖胃汤面"});
            heroPool.add(new String[]{"🥗", "清爽时蔬"});
            heroPool.add(new String[]{"🍲", "一锅炖菜"});
        }
        heroIndex = 0;
        tvHeroDish.setText(heroPool.get(0)[1]);
        tvHeroEmoji.setText(heroPool.get(0)[0]);

        if (expCount > 0) {
            Anim.pulse(tvStatExpiring);
        }
    }

    private String recipeEmoji(Context ctx, Recipe r) {
        if (r.ingredients != null && !r.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(ctx, r.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }

    private void cycleHero() {
        if (heroPool.size() <= 1 || !isAdded()) return;
        heroIndex = (heroIndex + 1) % heroPool.size();
        String[] item = heroPool.get(heroIndex);
        float shift = Ui.dp(requireContext(), 16);
        tvHeroDish.animate().cancel();
        tvHeroDish.animate().alpha(0f).translationX(-shift).setDuration(180).withEndAction(() -> {
            if (!isAdded()) return;
            tvHeroDish.setText(item[1]);
            tvHeroDish.setTranslationX(shift);
            tvHeroDish.animate().alpha(1f).translationX(0f).setDuration(300)
                    .setInterpolator(new OvershootInterpolator(1.4f)).start();
            tvHeroEmoji.setText(item[0]);
            Anim.pop(tvHeroEmoji);
        }).start();
    }
}
