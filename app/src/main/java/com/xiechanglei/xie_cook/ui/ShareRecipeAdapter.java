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
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 局域网分享：可多选的菜谱列表 */
public class ShareRecipeAdapter extends RecyclerView.Adapter<ShareRecipeAdapter.VH> {
    public interface Listener {
        void onToggle(Recipe r);
    }

    private final List<Recipe> data = new ArrayList<>();
    private final Set<Long> selected = new HashSet<>();
    private final Set<Long> animated = new HashSet<>();
    private Listener listener;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(List<Recipe> list) {
        data.clear();
        data.addAll(list);
        notifyDataSetChanged();
    }

    public void setSelected(Set<Long> ids) {
        selected.clear();
        if (ids != null) selected.addAll(ids);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_share_recipe, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Recipe r = data.get(position);
        h.title.setText(r.title);
        h.meta.setText("⏱ " + r.duration + " 分钟 · " + r.ingredients.size() + " 种配料 · " + r.steps.size() + " 步");
        h.emoji.setText(emojiFor(h.emoji.getContext(), r));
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
        final TextView check, emoji, title, meta;

        VH(@NonNull View v) {
            super(v);
            check = v.findViewById(R.id.tvShareCheck);
            emoji = v.findViewById(R.id.tvShareEmoji);
            title = v.findViewById(R.id.tvShareTitle);
            meta = v.findViewById(R.id.tvShareMeta);
        }
    }
}
