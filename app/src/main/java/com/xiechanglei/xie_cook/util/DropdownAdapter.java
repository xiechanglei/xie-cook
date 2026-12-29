package com.xiechanglei.xie_cook.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.xiechanglei.xie_cook.R;

import java.util.List;
import java.util.Map;

/** 带食材小图标的下拉列表适配器，配合 bg_dropdown 背景使用 */
public class DropdownAdapter extends ArrayAdapter<String> {
    private final Map<String, String> emojiMap;

    public DropdownAdapter(Context ctx, List<String> names, Map<String, String> emojiMap) {
        super(ctx, R.layout.item_dropdown, R.id.tvDropName, names);
        this.emojiMap = emojiMap;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return build(position, convertView, parent);
    }

    @Override
    public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return build(position, convertView, parent);
    }

    private View build(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        if (row == null || row.findViewById(R.id.tvDropEmoji) == null) {
            row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dropdown, parent, false);
        }
        String name = getItem(position);
        TextView emoji = row.findViewById(R.id.tvDropEmoji);
        TextView label = row.findViewById(R.id.tvDropName);
        String e = emojiMap == null || name == null ? null : emojiMap.get(name);
        emoji.setText(e == null || e.isEmpty() ? "🍽️" : e);
        label.setText(name == null ? "" : name);
        return row;
    }
}
