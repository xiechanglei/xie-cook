package com.xiechanglei.xie_cook.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.net.LanShareManager;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 局域网发现到的附近设备（以厨师名号展示） */
public class LanDeviceAdapter extends RecyclerView.Adapter<LanDeviceAdapter.VH> {
    public interface Listener {
        void onPick(LanShareManager.Device d);
    }

    private static final String[] AVATARS = {"👨‍🍳", "👩‍🍳", "🧑‍🍳", "🍳", "🥘", "🍜", "🍲", "🥟"};

    private final List<LanShareManager.Device> data = new ArrayList<>();
    private final Set<String> animated = new HashSet<>();
    private Listener listener;

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(List<LanShareManager.Device> list) {
        data.clear();
        data.addAll(list);
        notifyDataSetChanged();
    }

    public static String avatarFor(String name) {
        if (name == null) return "👨‍🍳";
        return AVATARS[Math.floorMod(name.hashCode(), AVATARS.length)];
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lan_device, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        LanShareManager.Device d = data.get(position);
        String name = d.name == null || d.name.isEmpty() ? "神秘大厨" : d.name;
        h.name.setText(name);
        h.sub.setText("局域网设备 · " + d.ip);
        h.avatar.setText(avatarFor(name));
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onPick(d);
        });
        Ui.pressScale(h.itemView);
        if (animated.add(d.id)) Anim.staggerIn(h.itemView, position);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView avatar, name, sub, send;

        VH(@NonNull View v) {
            super(v);
            avatar = v.findViewById(R.id.tvDeviceAvatar);
            name = v.findViewById(R.id.tvDeviceName);
            sub = v.findViewById(R.id.tvDeviceSub);
            send = v.findViewById(R.id.tvDeviceSend);
        }
    }
}
