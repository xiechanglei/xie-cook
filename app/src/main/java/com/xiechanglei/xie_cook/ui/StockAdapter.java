package com.xiechanglei.xie_cook.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StockAdapter extends RecyclerView.Adapter<StockAdapter.VH> {
    public interface Listener {
        void onStockClick(StockItem item);

        void onStockLongClick(StockItem item);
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
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stock, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        StockItem s = data.get(position);
        int days = s.daysLeft();
        h.emoji.setText(s.emoji.isEmpty() ? "🍽️" : s.emoji);
        Ui.tintBg(h.avatarBox, Ui.categoryBg(s.category));
        if (s.photo != null && !s.photo.isEmpty()) {
            h.photo.setVisibility(View.VISIBLE);
            h.emoji.setVisibility(View.GONE);
            ImageLoader.load(h.photo, s.photo, 160, 160);
        } else {
            h.photo.setVisibility(View.GONE);
            h.emoji.setVisibility(View.VISIBLE);
        }
        h.name.setText(s.name);
        String sub = s.storage + " · " + s.amountText();
        if (s.category != null && !s.category.isEmpty()) sub += " · " + s.category;
        sub += " · 购买 " + DateUtil.shortDate(s.purchaseDate);
        h.sub.setText(sub);

        h.days.setText(DateUtil.daysLeftText(days));
        Ui.tintBg(h.days, Ui.statusBg(days));
        h.days.setTextColor(Ui.statusColor(days));
        h.expiry.setText(DateUtil.shortDate(s.expiryDate()) + " 到期");

        h.pb.setProgress(s.freshnessPercent());
        int color = Ui.statusColor(days);
        h.pb.setProgressTintList(ColorStateList.valueOf(color));
        h.pb.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFF1EFEA));

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onStockClick(s);
        });
        h.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onStockLongClick(s);
                return true;
            }
            return false;
        });
        Ui.pressScale(h.itemView);
        if (animated.add(s.id)) {
            Anim.staggerIn(h.itemView, position);
            if (days <= 2) Anim.pulse(h.days);
        }
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView emoji, name, sub, days, expiry;
        final ImageView photo;
        final View avatarBox;
        final ProgressBar pb;

        VH(@NonNull View v) {
            super(v);
            emoji = v.findViewById(R.id.tvStockEmoji);
            photo = v.findViewById(R.id.ivStockPhoto);
            avatarBox = v.findViewById(R.id.boxStockEmoji);
            name = v.findViewById(R.id.tvStockName);
            sub = v.findViewById(R.id.tvStockSub);
            days = v.findViewById(R.id.tvStockDays);
            expiry = v.findViewById(R.id.tvStockExpiry);
            pb = v.findViewById(R.id.pbStockFresh);
        }
    }
}
