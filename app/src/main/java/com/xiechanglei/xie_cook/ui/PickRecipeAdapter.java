package com.xiechanglei.xie_cook.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 采购生成页的菜谱多选列表 */
public class PickRecipeAdapter extends RecyclerView.Adapter<PickRecipeAdapter.VH> {
    public interface Listener {
        void onToggle(Recipe r);
    }

    private final List<Recipe> data = new ArrayList<>();
    private final Map<Long, Recommender.Match> matches = new HashMap<>();
    private final Set<Long> selected = new HashSet<>();
    private final Set<Long> animated = new HashSet<>();
    private Listener listener;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(List<Recipe> list, Map<Long, Recommender.Match> matchMap, Set<Long> selectedIds) {
        data.clear();
        data.addAll(list);
        matches.clear();
        if (matchMap != null) matches.putAll(matchMap);
        selected.clear();
        if (selectedIds != null) selected.addAll(selectedIds);
        animated.clear();
        notifyDataSetChanged();
    }

    public void setSelected(Set<Long> selectedIds) {
        selected.clear();
        if (selectedIds != null) selected.addAll(selectedIds);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pick_recipe, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Recipe r = data.get(position);
        h.title.setText(r.title);
        String meta = "⏱ " + r.duration + " 分钟 · " + r.ingredients.size() + " 种配料";
        if (r.steps.size() > 0) meta += " · " + r.steps.size() + " 步";
        h.meta.setText(meta);
        h.emoji.setText(emojiFor(h.emoji.getContext(), r));

        Recommender.Match m = matches.get(r.id);
        if (m == null) {
            h.match.setVisibility(View.GONE);
        } else {
            h.match.setVisibility(View.VISIBLE);
            if (m.canCook()) {
                h.match.setText("现在能做");
                Ui.tintBg(h.match, 0xFFD9F7E8);
                h.match.setTextColor(0xFF065F3C);
            } else {
                String miss = m.missingSummary();
                if (miss.length() > 8) miss = miss.substring(0, 8) + "…";
                h.match.setText("差 " + m.missingIngredients.size() + " 样：" + miss);
                Ui.tintBg(h.match, 0xFFFEF3C7);
                h.match.setTextColor(0xFF92400E);
            }
        }

        boolean sel = selected.contains(r.id);
        if (sel) {
            h.check.setBackgroundResource(R.drawable.bg_check_on);
            h.check.setText("✓");
            h.check.setTextColor(0xFFFFFFFF);
        } else {
            h.check.setBackgroundResource(R.drawable.bg_check_off);
            h.check.setText("");
        }
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onToggle(r);
        });
        Ui.pressScale(h.itemView);
        if (animated.add(r.id)) Anim.staggerIn(h.itemView, position);
    }

    private String emojiFor(Context ctx, Recipe r) {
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
        final TextView check, title, meta, match, emoji;

        VH(@NonNull View v) {
            super(v);
            check = v.findViewById(R.id.tvPickCheck);
            title = v.findViewById(R.id.tvPickTitle);
            meta = v.findViewById(R.id.tvPickMeta);
            match = v.findViewById(R.id.tvPickMatch);
            emoji = v.findViewById(R.id.tvPickEmoji);
        }
    }
}
