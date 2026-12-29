package com.xiechanglei.xie_cook.util;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.R;

import java.io.OutputStream;

/** 赞赏码弹窗：纯静态二维码，保存到相册后由微信扫码，不接入任何支付 SDK */
public class DonatePrompt {
    public static void show(Activity act, Runnable onDone) {
        View v = LayoutInflater.from(act).inflate(R.layout.dialog_donate, null);
        AlertDialog dlg = new MaterialAlertDialogBuilder(act)
                .setView(v)
                .setNegativeButton("关闭", null)
                .setPositiveButton("保存到相册", null)
                .create();
        dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            boolean saved = saveToGallery(act);
            dlg.dismiss();
            if (saved) {
                Toast.makeText(act.getApplicationContext(),
                        "已保存到相册，打开微信扫一扫 → 相册选它就好 ☕", Toast.LENGTH_LONG).show();
                if (onDone != null) onDone.run();
            } else {
                Toast.makeText(act.getApplicationContext(),
                        "保存失败了，截个图也能扫哦 😅", Toast.LENGTH_SHORT).show();
            }
        }));
        dlg.show();
    }

    private static boolean saveToGallery(Context ctx) {
        Bitmap bmp = null;
        try {
            bmp = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.donate_qr);
            if (bmp == null) return false;
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "xiecook_donate_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/我的厨房");
            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                if (os == null) return false;
                return bmp.compress(Bitmap.CompressFormat.JPEG, 100, os);
            }
        } catch (Exception e) {
            return false;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }
}
