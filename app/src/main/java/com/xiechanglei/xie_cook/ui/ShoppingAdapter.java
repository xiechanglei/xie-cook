package com.xiechanglei.xie_cook.ui;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.model.ShoppingItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ShoppingAdapter extends RecyclerView.Adapter<ShoppingAdapter.VH> {
    public interface Listener {
        void onToggle(ShoppingItem item);

        void onDelete(ShoppingItem item);

        /** 单项直接入库为储备 */
        void onStockIn(ShoppingItem item);
    }

    private final List<ShoppingItem> data = new ArrayList<>();
    private final Set<Long> animated = new HashSet<>();
    private Listener listener;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(List<ShoppingItem> list) {
        data.clear();
        data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_shopping, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ShoppingItem s = data.get(position);
        h.emoji.setText(s.emoji == null || s.emoji.isEmpty() ? "🛒" : s.emoji);
        h.name.setText(s.name);
        StringBuilder sub = new StringBuilder();
        if (s.amount != null && !s.amount.isEmpty()) sub.append(s.amount);
        if (s.source != null && !s.source.isEmpty()) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(s.source);
        }
        h.amount.setText(sub.toString());

        if (s.checked) {
            h.check.setBackgroundResource(R.drawable.bg_check_on);
            h.check.setText("✓");
            h.check.setTextColor(0xFFFFFFFF);
            h.name.setPaintFlags(h.name.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            h.name.setTextColor(0xFF9BADA4);
            h.emoji.setAlpha(0.5f);
            h.amount.setAlpha(0.6f);
        } else {
            h.check.setBackgroundResource(R.drawable.bg_check_off);
            h.check.setText("");
            h.name.setPaintFlags(h.name.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            h.name.setTextColor(0xFF12201A);
            h.emoji.setAlpha(1f);
            h.amount.setAlpha(1f);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onToggle(s);
        });
        h.del.setOnClickListener(v -> {
            if (listener != null) listener.onDelete(s);
        });
        h.stockIn.setOnClickListener(v -> {
            if (listener != null) listener.onStockIn(s);
        });
        Ui.pressScale(h.itemView);
        if (animated.add(s.id)) Anim.staggerIn(h.itemView, position);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView check, emoji, name, amount, del, stockIn;

        VH(@NonNull View v) {
            super(v);
            check = v.findViewById(R.id.tvShopCheck);
            emoji = v.findViewById(R.id.tvShopEmoji);
            name = v.findViewById(R.id.tvShopName);
            amount = v.findViewById(R.id.tvShopAmount);
            del = v.findViewById(R.id.tvShopDelete);
            stockIn = v.findViewById(R.id.btnShopStockIn);
        }
    }
}
