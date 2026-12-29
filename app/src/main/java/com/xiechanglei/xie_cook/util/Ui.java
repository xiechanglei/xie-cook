package com.xiechanglei.xie_cook.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.xiechanglei.xie_cook.R;

import java.util.List;
import java.util.function.IntConsumer;

public class Ui {
    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** 让内容延伸到系统栏下方，并设置浅色状态栏图标 */
    public static void edgeToEdge(Activity a) {
        Window w = a.getWindow();
        WindowCompat.setDecorFitsSystemWindows(w, false);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        WindowInsetsControllerCompat ctrl = WindowCompat.getInsetsController(w, w.getDecorView());
        ctrl.setAppearanceLightStatusBars(true);
        ctrl.setAppearanceLightNavigationBars(true);
    }

    /** 为视图顶部增加状态栏内边距 */
    public static void applyTopInset(View v) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(pl, pt + sys.top, pr, pb);
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    /** 为视图底部增加导航栏内边距 */
    public static void applyBottomInset(View v) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(pl, pt, pr, pb + sys.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    /** 顶部 + 底部都避让系统栏 */
    public static void applyVerticalInsets(View v) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(pl, pt + sys.top, pr, pb + sys.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    public static void tintBg(View v, int color) {
        Drawable bg = v.getBackground();
        if (bg != null) {
            bg = bg.mutate();
            bg.setTint(color);
            v.setBackground(bg);
        } else {
            v.setBackgroundColor(color);
        }
    }

    public static void setTextColorList(TextView tv, int color) {
        tv.setTextColor(color);
    }

    public static void tintBgList(View v, ColorStateList list) {
        v.setBackgroundTintList(list);
    }

    // 剩余天数对应的颜色
    public static int statusColor(int daysLeft) {
        if (daysLeft < 0) return 0xFFE5484D;
        if (daysLeft <= 2) return 0xFFFF6B4A;
        if (daysLeft <= 5) return 0xFFB26A00;
        return 0xFF2E9E6B;
    }

    public static int statusBg(int daysLeft) {
        if (daysLeft < 0) return 0xFFFDECEC;
        if (daysLeft <= 2) return 0xFFFFEDE8;
        if (daysLeft <= 5) return 0xFFFFF3E0;
        return 0xFFE6F4EC;
    }

    public static int categoryColor(String category) {
        if (category == null) return 0xFF7C8B82;
        switch (category) {
            case "蔬菜":
                return 0xFF2E9E6B;
            case "肉蛋":
                return 0xFFFF6B4A;
            case "水产":
                return 0xFF4A90E2;
            case "主食":
                return 0xFFC98A1B;
            case "水果":
                return 0xFFE05B8C;
            case "乳制品":
                return 0xFF6C7BD9;
            case "豆制品":
                return 0xFFB07B4F;
            case "菌菇":
                return 0xFF9C6B4E;
            case "干货":
                return 0xFFB98532;
            case "调味料":
                return 0xFF8E6FCB;
            default:
                return 0xFF7C8B82;
        }
    }

    public static int categoryBg(String category) {
        if (category == null) return 0xFFF1EFEA;
        switch (category) {
            case "蔬菜":
                return 0xFFE6F4EC;
            case "肉蛋":
                return 0xFFFFEDE8;
            case "水产":
                return 0xFFEAF2FD;
            case "主食":
                return 0xFFFFF4DF;
            case "水果":
                return 0xFFFDEBF2;
            case "乳制品":
                return 0xFFEDEFFB;
            case "豆制品":
                return 0xFFF6EEE7;
            case "菌菇":
                return 0xFFF3EAE6;
            case "干货":
                return 0xFFFBF1E2;
            case "调味料":
                return 0xFFF1ECFA;
            default:
                return 0xFFF1EFEA;
        }
    }

    /** 用 item_chip 模板填充单选 ChipGroup */
    public static void populateChips(ChipGroup group, List<String> items, String selected, IntConsumer onSelect) {
        group.removeAllViews();
        group.setSingleSelection(true);
        for (int i = 0; i < items.size(); i++) {
            String text = items.get(i);
            Chip chip = (Chip) LayoutInflater.from(group.getContext()).inflate(R.layout.item_chip, group, false);
            chip.setId(View.generateViewId());
            chip.setText(text);
            chip.setTag(i);
            group.addView(chip);
            if (text.equals(selected)) chip.setChecked(true);
        }
        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty() || onSelect == null) return;
            View v = g.findViewById(ids.get(0));
            if (v != null && v.getTag() instanceof Integer) onSelect.accept((Integer) v.getTag());
        });
    }

    public static void selectChip(ChipGroup group, String text) {
        if (group == null || text == null) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View c = group.getChildAt(i);
            if (c instanceof Chip) {
                Chip chip = (Chip) c;
                if (text.contentEquals(chip.getText())) {
                    if (!chip.isChecked()) chip.setChecked(true);
                    return;
                }
            }
        }
    }

    public static String defaultEmoji(String category) {
        if (category == null) return "🍽️";
        switch (category) {
            case "蔬菜":
                return "🥬";
            case "肉蛋":
                return "🍗";
            case "水产":
                return "🐟";
            case "主食":
                return "🍚";
            case "水果":
                return "🍎";
            case "乳制品":
                return "🥛";
            case "豆制品":
                return "🫘";
            case "菌菇":
                return "🍄";
            case "干货":
                return "🌰";
            case "调味料":
                return "🧂";
            default:
                return "🍽️";
        }
    }

    /** 统一下拉列表的圆角卡片外观与宽度 */
    public static void styleDropdown(android.widget.AutoCompleteTextView v) {
        if (v == null) return;
        Context c = v.getContext();
        v.setDropDownBackgroundDrawable(ContextCompat.getDrawable(c, R.drawable.bg_dropdown));
        v.setDropDownVerticalOffset(dp(c, 6));
        v.setDropDownWidth(android.view.ViewGroup.LayoutParams.MATCH_PARENT);
    }

    /** 按下去轻微缩小的趣味反馈 */
    public static void pressScale(View v) {
        v.setOnTouchListener((view, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(180)
                            .setInterpolator(new OvershootInterpolator(1.6f)).start();
                    break;
            }
            return false;
        });
    }
}
