package com.xiechanglei.xie_cook.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 菜谱卡片列表（首页推荐、菜谱页共用） */
public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.VH> {
    public interface Listener {
        void onRecipeClick(Recipe r);

        void onRecipeLongClick(Recipe r);
    }

    private final List<Recipe> data = new ArrayList<>();
    private final Map<Long, Recommender.Match> matches = new HashMap<>();
    private final Set<Long> animated = new HashSet<>();
    private Listener listener;
    private boolean showMatch = true;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setShowMatch(boolean show) {
        this.showMatch = show;
    }

    public void setData(List<Recipe> list, Map<Long, Recommender.Match> matchMap) {
        data.clear();
        data.addAll(list);
        matches.clear();
        if (matchMap != null) matches.putAll(matchMap);
        animated.clear();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recipe_card, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Recipe r = data.get(position);
        h.title.setText(r.title);
        String meta = "⏱ " + r.duration + " 分钟";
        if (r.servings != null && !r.servings.isEmpty()) meta += " · 👥 " + r.servings;
        if (r.difficulty != null && !r.difficulty.isEmpty()) meta += " · ⭐ " + r.difficulty;
        h.meta.setText(meta);

        String nut = r.nutrition == null ? "" : r.nutrition.trim();
        int nl = nut.indexOf('\n');
        if (nl > 0) nut = nut.substring(0, nl);
        if (!nut.isEmpty()) {
            h.nutrition.setText("🥗 " + nut);
        } else {
            h.nutrition.setText("🥗 " + r.ingredients.size() + " 种配料 · " + r.steps.size() + " 个步骤");
        }

        if (r.cover != null && !r.cover.isEmpty()) {
            h.cover.setVisibility(View.VISIBLE);
            h.emoji.setVisibility(View.GONE);
            ImageLoader.load(h.cover, r.cover, 720, 480);
        } else {
            h.cover.setVisibility(View.GONE);
            h.cover.setImageDrawable(null);
            h.emoji.setVisibility(View.VISIBLE);
            h.emoji.setText(recipeEmoji(h.emoji.getContext(), r));
        }

        Recommender.Match m = matches.get(r.id);
        if (!showMatch || m == null) {
            h.match.setVisibility(View.GONE);
        } else {
            h.match.setVisibility(View.VISIBLE);
            if (m.canCook()) {
                h.match.setText(m.expiringUsed > 0 ? "现在能做 · 消耗临期" : "现在能做");
                Ui.tintBg(h.match, 0xFFE6F4EC);
                h.match.setTextColor(0xFF1F7A50);
            } else {
                h.match.setText("差 " + m.missingIngredients.size() + " 样");
                Ui.tintBg(h.match, 0xFFFFF3E0);
                h.match.setTextColor(0xFFA86400);
            }
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onRecipeClick(r);
        });
        h.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onRecipeLongClick(r);
                return true;
            }
            return false;
        });
        Ui.pressScale(h.itemView);
        if (animated.add(r.id)) Anim.staggerIn(h.itemView, position);
    }

    private String recipeEmoji(android.content.Context ctx, Recipe r) {
        if (ctx != null && r.ingredients != null && !r.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(ctx, r.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView cover;
        final TextView emoji, title, meta, nutrition, match;

        VH(@NonNull View v) {
            super(v);
            cover = v.findViewById(R.id.imgCover);
            emoji = v.findViewById(R.id.tvCoverEmoji);
            title = v.findViewById(R.id.tvRecipeTitle);
            meta = v.findViewById(R.id.tvRecipeMeta);
            nutrition = v.findViewById(R.id.tvRecipeNutrition);
            match = v.findViewById(R.id.tvRecipeMatch);
        }
    }
}
