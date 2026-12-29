package com.xiechanglei.xie_cook.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import com.xiechanglei.xie_cook.model.Recipe;

import java.util.ArrayList;
import java.util.List;

/** 把一道菜的制作全流程画成一张好看的分享海报 */
public class PosterGenerator {
    private static final int W = 1080;
    private static final int PAD = 64;
    private static final int CREAM = 0xFFF5F8F6;
    private static final int GREEN = 0xFF12B76A;
    private static final int GREEN_DARK = 0xFF065F3C;
    private static final int GREEN_LIGHT = 0xFFD9F7E8;
    private static final int TEXT = 0xFF12201A;
    private static final int TEXT_SUB = 0xFF4D5E56;
    private static final int TEXT_MUTED = 0xFF9BADA4;

    public static Bitmap generate(Recipe r) {
        Bitmap cover = ImageLoader.decodeFile(r.cover, 1080, 800);
        int height = render(null, r, cover);
        Bitmap bmp = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888);
        render(new Canvas(bmp), r, cover);
        return bmp;
    }

    /** canvas 传 null 时只测量高度；同一套排版逻辑保证测量与绘制完全一致 */
    private static int render(Canvas c, Recipe r, Bitmap cover) {
        int x = PAD;
        int contentW = W - PAD * 2;
        int y = 64;

        if (c != null) {
            c.drawColor(CREAM);
            Paint deco = new Paint(Paint.ANTI_ALIAS_FLAG);
            deco.setColor(0x1212B76A);
            c.drawCircle(W + 40, 80, 280, deco);
            deco.setColor(0x14FF8A3D);
            c.drawCircle(W - 40, 80, 150, deco);
        }

        // 品牌胶囊 + 日期
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextSize(28);
        String brand = "我的厨房 · 手作食谱";
        float bw = p.measureText(brand) + 48;
        if (c != null) {
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(GREEN);
            c.drawRoundRect(x, y, x + bw, y + 52, 26, 26, bg);
            p.setColor(0xFFFFFFFF);
            c.drawText(brand, x + 24, y + 36, p);
        }
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(26);
        p.setColor(TEXT_MUTED);
        p.setTextAlign(Paint.Align.RIGHT);
        if (c != null) c.drawText(DateUtil.prettyDate(System.currentTimeMillis()), W - PAD, y + 36, p);
        p.setTextAlign(Paint.Align.LEFT);
        y += 52 + 34;

        // 标题
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextSize(58);
        p.setColor(TEXT);
        StaticLayout title = layout(r.title, p, contentW, 3);
        if (c != null) {
            c.save();
            c.translate(x, y);
            title.draw(c);
            c.restore();
        }
        y += title.getHeight() + 16;

        // 简介
        if (r.description != null && !r.description.trim().isEmpty()) {
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(28);
            p.setColor(TEXT_MUTED);
            StaticLayout desc = layout(r.description.trim(), p, contentW, 4);
            if (c != null) {
                c.save();
                c.translate(x, y);
                desc.draw(c);
                c.restore();
            }
            y += desc.getHeight() + 24;
        }

        // 信息胶囊
        List<String> metas = new ArrayList<>();
        metas.add("⏱ " + r.duration + " 分钟");
        if (r.servings != null && !r.servings.isEmpty()) metas.add("👥 " + r.servings);
        if (r.difficulty != null && !r.difficulty.isEmpty()) metas.add("⭐ " + r.difficulty);
        int[] metaBg = {GREEN_LIGHT, 0xFFFFEFE3, 0xFFFEF3C7};
        int[] metaFg = {GREEN_DARK, 0xFF7A3E12, 0xFF92400E};
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextSize(26);
        float mx = x;
        for (int i = 0; i < metas.size(); i++) {
            String m = metas.get(i);
            float mw = p.measureText(m) + 44;
            if (mx + mw > W - PAD) break;
            if (c != null) {
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(metaBg[i % 3]);
                c.drawRoundRect(mx, y, mx + mw, y + 54, 27, 27, bg);
                p.setColor(metaFg[i % 3]);
                c.drawText(m, mx + 22, y + 37, p);
            }
            mx += mw + 16;
        }
        y += 54 + 28;

        // 封面
        int coverH = 500;
        RectF coverRect = new RectF(x, y, x + contentW, y + coverH);
        if (c != null) {
            Path clip = new Path();
            clip.addRoundRect(coverRect, 36, 36, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            if (cover != null) {
                float scale = Math.max(coverRect.width() / cover.getWidth(), coverRect.height() / cover.getHeight());
                float dw = cover.getWidth() * scale;
                float dh = cover.getHeight() * scale;
                float left = coverRect.left + (coverRect.width() - dw) / 2f;
                float top = coverRect.top + (coverRect.height() - dh) / 2f;
                c.drawBitmap(cover, null, new RectF(left, top, left + dw, top + dh), new Paint(Paint.FILTER_BITMAP_FLAG));
            } else {
                Paint bg = new Paint();
                bg.setColor(GREEN_LIGHT);
                c.drawRect(coverRect, bg);
                Paint ep = new Paint(Paint.ANTI_ALIAS_FLAG);
                ep.setTextAlign(Paint.Align.CENTER);
                ep.setTextSize(210);
                c.drawText("🍳", coverRect.centerX(), coverRect.centerY() + 72, ep);
            }
            c.restore();
        }
        y += coverH + 42;

        // 配料表
        if (!r.ingredients.isEmpty()) {
            y = sectionTitle(c, "🧺 配料表", x, y);
            int lineH = 52;
            int cardH = 34 + r.ingredients.size() * lineH + 16;
            if (c != null) {
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(0xFFFFFFFF);
                c.drawRoundRect(x, y, x + contentW, y + cardH, 28, 28, bg);
            }
            Paint np = new Paint(Paint.ANTI_ALIAS_FLAG);
            np.setTextSize(29);
            np.setColor(TEXT);
            Paint ap = new Paint(Paint.ANTI_ALIAS_FLAG);
            ap.setTextSize(28);
            ap.setColor(TEXT_MUTED);
            ap.setTextAlign(Paint.Align.RIGHT);
            float ly = y + 34;
            for (Recipe.Line line : r.ingredients) {
                if (c != null) {
                    Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dot.setColor(GREEN);
                    c.drawCircle(x + 38, ly + 19, 6, dot);
                    c.drawText(TextUtils.ellipsize(line.name, new TextPaint(np), contentW * 0.5f, TextUtils.TruncateAt.END).toString(), x + 60, ly + 30, np);
                    if (line.amount != null && !line.amount.isEmpty()) {
                        c.drawText(TextUtils.ellipsize(line.amount, new TextPaint(ap), contentW * 0.36f, TextUtils.TruncateAt.END).toString(), x + contentW - 36, ly + 30, ap);
                    }
                }
                ly += lineH;
            }
            y += cardH + 26;
        }

        // 调味料
        if (!r.seasonings.isEmpty()) {
            y = sectionTitle(c, "🧂 调味料", x, y);
            StringBuilder sb = new StringBuilder();
            for (Recipe.Line l : r.seasonings) {
                if (sb.length() > 0) sb.append("  ·  ");
                sb.append(l.name);
                if (l.amount != null && !l.amount.isEmpty()) sb.append(" ").append(l.amount);
            }
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(28);
            p.setColor(TEXT_SUB);
            StaticLayout sl = layout(sb.toString(), p, contentW - 60, 5);
            int cardH = sl.getHeight() + 52;
            if (c != null) {
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(0xFFFFFFFF);
                c.drawRoundRect(x, y, x + contentW, y + cardH, 28, 28, bg);
                c.save();
                c.translate(x + 30, y + 26);
                sl.draw(c);
                c.restore();
            }
            y += cardH + 26;
        }

        // 制作步骤
        int stepIndex = 0;
        boolean hasStep = false;
        for (Recipe.Step s : r.steps) {
            if (s.text != null && !s.text.trim().isEmpty()) hasStep = true;
        }
        if (hasStep) {
            y = sectionTitle(c, "👩‍🍳 制作步骤", x, y);
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextSize(29);
            tp.setColor(TEXT);
            int textW = contentW - 72;
            for (Recipe.Step s : r.steps) {
                if (s.text == null || s.text.trim().isEmpty()) continue;
                stepIndex++;
                StaticLayout stl = layout(s.text.trim(), tp, textW, 12);
                int rowH = Math.max(stl.getHeight(), 52);
                if (c != null) {
                    Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG);
                    circle.setColor(GREEN);
                    c.drawCircle(x + 22, y + 22, 22, circle);
                    Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
                    num.setColor(0xFFFFFFFF);
                    num.setTextSize(24);
                    num.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    num.setTextAlign(Paint.Align.CENTER);
                    c.drawText(String.valueOf(stepIndex), x + 22, y + 31, num);
                    Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    linePaint.setColor(0xFFDCE5E0);
                    linePaint.setStrokeWidth(3);
                    if (stepIndex < r.steps.size()) {
                        c.drawLine(x + 22, y + 50, x + 22, y + rowH + 16, linePaint);
                    }
                    c.save();
                    c.translate(x + 64, y);
                    stl.draw(c);
                    c.restore();
                }
                y += rowH + 30;
            }
            y += 6;
        }

        // 营养贴士
        if (r.nutrition != null && !r.nutrition.trim().isEmpty()) {
            y = sectionTitle(c, "🥗 营养贴士", x, y);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(28);
            p.setColor(GREEN_DARK);
            y = drawTextCard(c, r.nutrition.trim(), p, contentW, x, y, GREEN_LIGHT);
        }

        // 小贴士
        if (r.tips != null && !r.tips.trim().isEmpty()) {
            y = sectionTitle(c, "💡 小贴士", x, y);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(28);
            p.setColor(TEXT_SUB);
            y = drawTextCard(c, r.tips.trim(), p, contentW, x, y, 0xFFFEF3C7);
        }

        // 页脚
        y += 6;
        if (c != null) {
            Paint line = new Paint();
            line.setColor(0xFFDCE5E0);
            line.setStrokeWidth(2);
            c.drawLine(x, y, W - PAD, y, line);
        }
        y += 28;
        p.setTextSize(26);
        p.setColor(GREEN);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.LEFT);
        if (c != null) c.drawText("我的厨房", x, y + 28, p);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(0xFF9BADA4);
        if (c != null) c.drawText("认真记录每一餐", W - PAD, y + 28, p);
        y += 28 + 54;
        return y;
    }

    private static int sectionTitle(Canvas c, String title, int x, int y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextSize(34);
        p.setColor(TEXT);
        if (c != null) c.drawText(title, x, y + 40, p);
        return y + 40 + 24;
    }

    private static int drawTextCard(Canvas c, String text, Paint paint, int contentW, int x, int y, int bgColor) {
        StaticLayout sl = layout(text, paint, contentW - 60, 8);
        int cardH = sl.getHeight() + 52;
        if (c != null) {
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(bgColor);
            c.drawRoundRect(x, y, x + contentW, y + cardH, 28, 28, bg);
            c.save();
            c.translate(x + 30, y + 26);
            sl.draw(c);
            c.restore();
        }
        return y + cardH + 26;
    }

    private static StaticLayout layout(String text, Paint paint, int width, int maxLines) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), new TextPaint(paint), Math.max(50, width))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0, 1.18f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();
    }
}
