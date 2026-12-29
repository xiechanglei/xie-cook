package com.xiechanglei.xie_cook.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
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

    /** 底部导航栏：键盘收起时避让导航栏，键盘弹出时不再叠加导航栏高度（已由外层避让键盘） */
    public static void applyBottomNavInset(View v) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(pl, pt, pr, pb + (ime.bottom > 0 ? 0 : sys.bottom));
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    /** 顶部 + 底部都避让系统栏，同时底部避让软键盘 */
    public static void applyVerticalInsets(View v) {
        applyVerticalInsets(v, null);
    }

    /** 顶部避让状态栏，底部同时避让导航栏与软键盘；onIme 回调键盘高度（收起时为 0） */
    public static void applyVerticalInsets(View v, IntConsumer onIme) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(sys.bottom, ime.bottom);
            view.setPadding(pl, pt + sys.top, pr, pb + bottom);
            if (onIme != null) onIme.accept(ime.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    /** 只避让软键盘底部（用于主页根布局：键盘弹出时底部导航与内容整体上推） */
    public static void applyImeInsets(View v) {
        final int pl = v.getPaddingLeft();
        final int pt = v.getPaddingTop();
        final int pr = v.getPaddingRight();
        final int pb = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(pl, pt, pr, pb + ime.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(v);
    }

    /**
     * 表单页专用：避让状态栏、导航栏与软键盘，并在输入框获得焦点或键盘弹出时
     * 自动把焦点控件滚动到键盘上方的可视区域。
     */
    public static void applyFormInsets(Activity act, View root, ScrollView scroll) {
        final int pl = root.getPaddingLeft();
        final int pt = root.getPaddingTop();
        final int pr = root.getPaddingRight();
        final int pb = root.getPaddingBottom();
        final int[] imeBottom = {0};
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(sys.bottom, ime.bottom);
            view.setPadding(pl, pt + sys.top, pr, pb + bottom);
            boolean changed = imeBottom[0] != ime.bottom;
            imeBottom[0] = ime.bottom;
            if (ime.bottom > 0) {
                scroll.postDelayed(() -> scrollFocusedIntoView(act, scroll),
                        changed ? 60 : 180);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        scroll.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
            if (newFocus != null) {
                scroll.postDelayed(() -> scrollFocusedIntoView(act, scroll), 260);
            }
        });
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (imeBottom[0] > 0) scrollFocusedIntoView(act, scroll);
        });
    }

    /** 将 ScrollView 内的焦点控件滚动到可见区域（键盘避让） */
    public static void scrollFocusedIntoView(Activity act, ScrollView scroll) {
        if (act == null || scroll == null) return;
        keepVisible(scroll, act.getCurrentFocus());
    }

    /** 把 ScrollView 内指定的控件（正在输入的输入框等）滚动到可见区域 */
    public static void keepVisible(ScrollView scroll, View f) {
        if (scroll == null || f == null || !isDescendantOf(f, scroll)) return;
        int h = scroll.getHeight();
        if (h <= 0) return;
        Rect r = new Rect();
        try {
            scroll.offsetDescendantRectToMyCoords(f, r);
        } catch (Exception e) {
            return;
        }
        int margin = dp(scroll.getContext(), 28);
        int delta = 0;
        if (r.bottom + margin > h) {
            delta = r.bottom + margin - h;
        } else if (r.top - margin < 0) {
            delta = r.top - margin;
        }
        if (delta != 0) scroll.smoothScrollBy(0, delta);
    }

    private static boolean isDescendantOf(View v, View ancestor) {
        ViewParent p = v.getParent();
        while (p != null) {
            if (p == ancestor) return true;
            p = p.getParent();
        }
        return false;
    }

    /**
     * 弹窗内嵌输入框时：窗口避让键盘，并在键盘弹出 / 输入框获焦时把输入框滚到可见区域。
     * 需在弹窗 show 后（setOnShowListener 中）调用。
     */
    public static void makeDialogImeSafe(AlertDialog dlg, ScrollView scroll, View input) {
        if (dlg == null || scroll == null) return;
        Window w = dlg.getWindow();
        if (w != null) {
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        // 边缘到边缘的弹窗窗口不会自动避让键盘，这里兜底：底部让出键盘高度并滚动输入框
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), ime.bottom);
            if (ime.bottom > 0 && input != null) {
                v.postDelayed(() -> keepVisible(scroll, input), 120);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(scroll);
        if (input != null) {
            input.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) scroll.postDelayed(() -> keepVisible(scroll, input), 280);
            });
        }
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
        if (daysLeft <= 2) return 0xFFFF8A3D;
        if (daysLeft <= 5) return 0xFFD97706;
        return 0xFF12B76A;
    }

    public static int statusBg(int daysLeft) {
        if (daysLeft < 0) return 0xFFFDECEC;
        if (daysLeft <= 2) return 0xFFFFEFE3;
        if (daysLeft <= 5) return 0xFFFEF3C7;
        return 0xFFD9F7E8;
    }

    public static int categoryColor(String category) {
        if (category == null) return 0xFF6B7A73;
        switch (category) {
            case "蔬菜":
                return 0xFF12B76A;
            case "肉蛋":
                return 0xFFFF8A3D;
            case "水产":
                return 0xFF3B82F6;
            case "主食":
                return 0xFFD97706;
            case "水果":
                return 0xFFEC4899;
            case "乳制品":
                return 0xFF8B5CF6;
            case "豆制品":
                return 0xFFB07B4F;
            case "菌菇":
                return 0xFF9C6B4E;
            case "干货":
                return 0xFFC98A1B;
            case "调味料":
                return 0xFF14B8A6;
            default:
                return 0xFF6B7A73;
        }
    }

    public static int categoryBg(String category) {
        if (category == null) return 0xFFEDF2EF;
        switch (category) {
            case "蔬菜":
                return 0xFFD9F7E8;
            case "肉蛋":
                return 0xFFFFEFE3;
            case "水产":
                return 0xFFEAF2FD;
            case "主食":
                return 0xFFFEF3C7;
            case "水果":
                return 0xFFFDE7F3;
            case "乳制品":
                return 0xFFF1ECFE;
            case "豆制品":
                return 0xFFF6EEE7;
            case "菌菇":
                return 0xFFF3EAE6;
            case "干货":
                return 0xFFFBF1E2;
            case "调味料":
                return 0xFFE6FAF7;
            default:
                return 0xFFEDF2EF;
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
