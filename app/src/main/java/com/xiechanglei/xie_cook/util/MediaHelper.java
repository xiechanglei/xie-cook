package com.xiechanglei.xie_cook.util;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** 图片/视频导入、保存到相册、分享、播放视频 */
public class MediaHelper {

    public static File mediaDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "media");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File newMediaFile(Context ctx, boolean video) {
        return new File(mediaDir(ctx), "m_" + System.currentTimeMillis() + (video ? ".mp4" : ".jpg"));
    }

    public static Uri uriFor(Context ctx, File f) {
        return FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", f);
    }

    public static Uri uriFor(Context ctx, String path) {
        return uriFor(ctx, new File(path));
    }

    /** 把相册/照片选择器返回的 uri 拷贝到应用私有目录，保证长期可用 */
    public static String importUri(Context ctx, Uri uri) {
        if (uri == null) return "";
        ContentResolver cr = ctx.getContentResolver();
        String ext = ".jpg";
        String type = cr.getType(uri);
        if (type != null) {
            if (type.contains("png")) ext = ".png";
            else if (type.contains("webp")) ext = ".webp";
            else if (type.contains("gif")) ext = ".gif";
            else if (type.contains("3gpp")) ext = ".3gp";
            else if (type.startsWith("video")) ext = ".mp4";
        }
        File out = new File(mediaDir(ctx), "m_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + ext);
        try (InputStream in = cr.openInputStream(uri); OutputStream os = new FileOutputStream(out)) {
            if (in == null) return "";
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                total += n;
                if (total > 300 * 1024 * 1024) break; // 300MB 上限保护
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isVideoPath(String p) {
        if (p == null) return false;
        String l = p.toLowerCase();
        return l.endsWith(".mp4") || l.endsWith(".3gp") || l.endsWith(".mov") || l.endsWith(".mkv");
    }

    public static void playVideo(Context ctx, String path) {
        try {
            Uri uri = uriFor(ctx, path);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "video/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(ctx, "没有找到可以播放视频的应用", Toast.LENGTH_SHORT).show();
        }
    }

    /** 保存图片到系统相册（Pictures/我的厨房） */
    public static boolean saveBitmapToGallery(Context ctx, Bitmap bmp, String name) {
        ContentResolver cr = ctx.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/我的厨房");
        v.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) return false;
            try (OutputStream os = cr.openOutputStream(uri)) {
                if (os == null) return false;
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, done, null, null);
            return true;
        } catch (Exception e) {
            if (uri != null) {
                try {
                    cr.delete(uri, null, null);
                } catch (Exception ignored) {
                }
            }
            return false;
        }
    }

    /** 通过系统分享面板分享海报 */
    public static void shareBitmap(Context ctx, Bitmap bmp, String name) {
        try {
            File dir = new File(ctx.getCacheDir(), "share");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, name + ".png");
            try (FileOutputStream os = new FileOutputStream(f)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            Uri uri = uriFor(ctx, f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_TEXT, "来自「我的厨房」的美食手账 · 一起动手做起来吧！");
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(send, "分享美食海报"));
        } catch (Exception e) {
            Toast.makeText(ctx, "分享失败了：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
