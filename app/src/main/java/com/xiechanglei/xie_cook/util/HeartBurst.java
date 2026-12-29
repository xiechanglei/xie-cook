package com.xiechanglei.xie_cook.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Random;

/** 赞赏保存后的比心动画：全屏透明层上飘出一圈爱心 */
public class HeartBurst {
    private static final String[] HEARTS = {"❤️", "🧡", "💛", "💚", "💗", "💖", "✨"};

    public static void play(Activity act) {
        if (act == null || act.isFinishing() || act.isDestroyed()) return;
        View content = act.findViewById(android.R.id.content);
        if (!(content instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) content;
        int w = root.getWidth();
        int h = root.getHeight();
        if (w <= 0 || h <= 0) return;

        FrameLayout layer = new FrameLayout(act);
        layer.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        layer.setClipChildren(false);
        layer.setClickable(false);
        layer.setFocusable(false);
        root.addView(layer);
        layer.bringToFront();

        Random rnd = new Random();

        // 中央「比心」文字
        TextView title = new TextView(act);
        title.setText("比心 ❤️ 谢谢你的喜欢");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF065F3C);
        title.setBackgroundResource(com.xiechanglei.xie_cook.R.drawable.bg_search);
        int ph = Ui.dp(act, 18);
        int pv = Ui.dp(act, 10);
        title.setPadding(ph, pv, ph, pv);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER;
        tlp.topMargin = Ui.dp(act, 20);
        layer.addView(title, tlp);
        title.setAlpha(0f);
        title.setScaleX(0.6f);
        title.setScaleY(0.6f);
        title.animate().alpha(1f).scaleX(1.08f).scaleY(1.08f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .setStartDelay(60)
                .withEndAction(() -> title.animate().scaleX(1f).scaleY(1f).setDuration(120)
                        .withEndAction(() -> title.animate().alpha(0f).translationY(-Ui.dp(act, 18))
                                .setStartDelay(900).setDuration(420)
                                .withEndAction(() -> layer.removeView(title)).start())
                        .start())
                .start();

        // 四周飘起的爱心
        float baseX = w / 2f;
        float baseY = h * 0.70f;
        int count = 16;
        for (int i = 0; i < count; i++) {
            final TextView tv = new TextView(act);
            tv.setText(HEARTS[i % HEARTS.length]);
            tv.setTextSize(20 + rnd.nextInt(18));
            tv.setAlpha(0f);
            int size = Ui.dp(act, 36);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
            lp.leftMargin = Math.round(baseX - size / 2f + (rnd.nextFloat() - 0.5f) * Ui.dp(act, 70));
            lp.topMargin = Math.round(baseY - size / 2f + (rnd.nextFloat() - 0.5f) * Ui.dp(act, 40));
            layer.addView(tv, lp);

            float dx = (rnd.nextFloat() - 0.5f) * w * 0.65f;
            float dy = -h * (0.16f + rnd.nextFloat() * 0.18f);
            float rot0 = (rnd.nextFloat() - 0.5f) * 30f;
            float rot1 = rot0 + (rnd.nextFloat() - 0.5f) * 60f;
            int dur = 900 + rnd.nextInt(500);
            int delay = i * 35 + rnd.nextInt(60);

            ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder(tv,
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, dx),
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, dy * 0.55f, dy),
                    PropertyValuesHolder.ofFloat(View.ROTATION, rot0, rot1),
                    PropertyValuesHolder.ofKeyframe(View.SCALE_X,
                            android.animation.Keyframe.ofFloat(0f, 0.2f),
                            android.animation.Keyframe.ofFloat(0.22f, 1.15f),
                            android.animation.Keyframe.ofFloat(1f, 0.8f)),
                    PropertyValuesHolder.ofKeyframe(View.SCALE_Y,
                            android.animation.Keyframe.ofFloat(0f, 0.2f),
                            android.animation.Keyframe.ofFloat(0.22f, 1.15f),
                            android.animation.Keyframe.ofFloat(1f, 0.8f)),
                    PropertyValuesHolder.ofKeyframe(View.ALPHA,
                            android.animation.Keyframe.ofFloat(0f, 0f),
                            android.animation.Keyframe.ofFloat(0.15f, 1f),
                            android.animation.Keyframe.ofFloat(0.72f, 1f),
                            android.animation.Keyframe.ofFloat(1f, 0f)));
            anim.setDuration(dur);
            anim.setStartDelay(delay);
            anim.setInterpolator(new AccelerateDecelerateInterpolator());
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    layer.removeView(tv);
                    if (layer.getChildCount() == 0) root.removeView(layer);
                }
            });
            anim.start();
        }

        // 兜底：动画结束后清掉透明层
        layer.postDelayed(() -> {
            if (layer.getParent() == root) root.removeView(layer);
        }, 2600);
    }
}
