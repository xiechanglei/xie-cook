package com.xiechanglei.xie_cook.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.PrivacyActivity;
import com.xiechanglei.xie_cook.R;

/** 首次启动隐私政策同意管理：同意前不做任何网络/数据初始化 */
public class PrivacyPolicy {
    /** 政策版本，内容重大更新时 +1，会重新弹窗征得同意 */
    public static final int VERSION = 1;
    private static final String PREFS = "xiecook_prefs";
    private static final String KEY_VERSION = "privacy_agreed_version";

    public static boolean isAgreed(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_VERSION, 0) >= VERSION;
    }

    public static void setAgreed(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_VERSION, VERSION).apply();
    }

    /** 展示不可取消的隐私政策弹窗；同意后执行 onAgree，不同意则退出应用 */
    public static AlertDialog showDialog(Activity act, Runnable onAgree) {
        View v = LayoutInflater.from(act).inflate(R.layout.dialog_privacy, null);
        AlertDialog dlg = new MaterialAlertDialogBuilder(act)
                .setView(v)
                .setCancelable(false)
                .create();
        dlg.setCanceledOnTouchOutside(false);
        v.findViewById(R.id.tvPrivacyLink).setOnClickListener(view ->
                act.startActivity(new Intent(act, PrivacyActivity.class)));
        v.findViewById(R.id.btnPrivacyDisagree).setOnClickListener(view -> {
            dlg.dismiss();
            act.finishAffinity();
        });
        v.findViewById(R.id.btnPrivacyAgree).setOnClickListener(view -> {
            setAgreed(act);
            dlg.dismiss();
            if (onAgree != null) onAgree.run();
        });
        dlg.show();
        return dlg;
    }
}
