package com.xiechanglei.xie_cook.util;

import android.content.Context;
import android.text.InputFilter;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.net.LanShareManager;

/** 厨师名号设置弹窗：首次使用时诙谐地要求报上名号，之后可随时修改 */
public class NamePrompt {
    public static void show(Context ctx, boolean firstTime, Runnable onDone) {
        LanShareManager lan = LanShareManager.get(ctx);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(ctx, 22);
        box.setPadding(pad, Ui.dp(ctx, 6), pad, 0);

        TextView tip = new TextView(ctx);
        tip.setTextSize(13);
        tip.setTextColor(0xFF6B7A73);
        tip.setLineSpacing(Ui.dp(ctx, 3), 1f);
        tip.setText(firstTime
                ? "江湖规矩，初来乍到先报个名号～\n\n扫描附近设备时，其他厨房看到的就是你的名号，比如「米其林在逃主厨」「深夜放毒小能手」「只会煮泡面但很自信」。\n\n放心，以后在首页点自己头像随时能改。"
                : "换个响亮点的名号？附近的大厨扫描时会看到新的你～");
        box.addView(tip);

        EditText et = new EditText(ctx);
        et.setBackgroundResource(R.drawable.bg_search);
        int ph = Ui.dp(ctx, 14);
        int pv = Ui.dp(ctx, 13);
        et.setPadding(ph, pv, ph, pv);
        et.setTextSize(15);
        et.setTextColor(0xFF12201A);
        et.setHintTextColor(0xFF9BADA4);
        et.setHint("你的名号，例如：隔壁老王");
        et.setSingleLine(true);
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        String cur = lan.getChefName();
        if (!cur.isEmpty()) {
            et.setText(cur);
            et.setSelection(cur.length());
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(ctx, 14);
        box.addView(et, lp);

        // 包一层 ScrollView：键盘顶出时弹窗可收缩、可滚动，输入框不会被键盘挡住
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(false);
        scroll.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dlg = new MaterialAlertDialogBuilder(ctx)
                .setTitle(firstTime ? "报上名来！👨‍🍳" : "改个名号 ✏️")
                .setView(scroll)
                .setCancelable(!firstTime)
                .setNegativeButton(firstTime ? null : "算了", null)
                .setPositiveButton(firstTime ? "就这名号！" : "保存", null)
                .create();
        dlg.setOnShowListener(d -> {
            Ui.makeDialogImeSafe(dlg, scroll, et);

            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) {
                    et.setError("名号不能是空的呀～");
                    Anim.wiggle(et);
                    return;
                }
                lan.setChefName(name);
                Toast.makeText(ctx.getApplicationContext(),
                        "名号已定：\"" + name + "\"，附近的大厨都能看到啦 🎉", Toast.LENGTH_SHORT).show();
                dlg.dismiss();
                if (onDone != null) onDone.run();
            });
        });
        dlg.show();
    }
}
