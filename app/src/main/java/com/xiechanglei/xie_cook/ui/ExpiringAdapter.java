package com.xiechanglei.xie_cook.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 首页横向的临期卡片 */
public class ExpiringAdapter extends RecyclerView.Adapter<ExpiringAdapter.VH> {
    public interface Listener {
        void onItemClick(StockItem item);
    }

    private final List<StockItem> data = new ArrayList<>();
    private final Set<Long> animated = new HashSet<>();
    private Listener listener;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(List<StockItem> list) {
        data.clear();
        data.addAll(list);
        animated.clear();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_expiring, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        StockItem s = data.get(position);
        h.emoji.setText(s.emoji);
        Ui.tintBg(h.emoji, Ui.categoryBg(s.category));
        h.name.setText(s.name);
        h.amount.setText(s.amountText());
        int days = s.daysLeft();
        h.days.setText(DateUtil.daysLeftText(days));
        Ui.tintBg(h.days, Ui.statusBg(days));
        h.days.setTextColor(Ui.statusColor(days));
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onItemClick(s);
        });
        Ui.pressScale(h.itemView);
        if (animated.add(s.id)) Anim.fadeUp(h.itemView, Math.min(position, 6) * 50L);
        if (days <= 2) Anim.pulse(h.days);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView emoji, name, amount, days;

        VH(@NonNull View v) {
            super(v);
            emoji = v.findViewById(R.id.tvExpEmoji);
            name = v.findViewById(R.id.tvExpName);
            amount = v.findViewById(R.id.tvExpAmount);
            days = v.findViewById(R.id.tvExpDays);
        }
    }
}
