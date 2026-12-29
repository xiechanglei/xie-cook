package com.xiechanglei.xie_cook.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.xiechanglei.xie_cook.R;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 轻量本地图片加载器：内存缓存 + 后台解码 + 淡入 */
public class ImageLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void load(ImageView iv, String path, int reqW, int reqH) {
        loadThumb(iv, path, false, reqW, reqH);
    }

    public static void loadThumb(ImageView iv, String path, boolean isVideo, int reqW, int reqH) {
        if (path == null || path.isEmpty()) {
            iv.setTag(R.id.image_load_tag, null);
            iv.setImageDrawable(null);
            return;
        }
        final String key = (isVideo ? "v:" : "i:") + path + "|" + reqW + "x" + reqH;
        iv.setTag(R.id.image_load_tag, key);
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setImageDrawable(null);
        POOL.execute(() -> {
            Bitmap bmp = isVideo ? decodeVideo(path, reqW) : decodeFile(path, reqW, reqH);
            if (bmp != null) CACHE.put(key, bmp);
            MAIN.post(() -> {
                Object tag = iv.getTag(R.id.image_load_tag);
                if (key.equals(tag) && bmp != null) {
                    iv.setAlpha(0.25f);
                    iv.setImageBitmap(bmp);
                    iv.animate().alpha(1f).setDuration(220).start();
                }
            });
        });
    }

    public static Bitmap decodeFile(String path, int reqW, int reqH) {
        if (path == null || path.isEmpty()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
                sample *= 2;
            }
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = sample;
            opt.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, opt);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap decodeVideo(String path, int reqW) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(path);
            Bitmap b = r.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b == null) b = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b == null) return null;
            if (b.getWidth() > reqW * 2) {
                float s = (reqW * 2f) / b.getWidth();
                b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * s), Math.round(b.getHeight() * s), true);
            }
            return b;
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
            }
        }
    }
}
