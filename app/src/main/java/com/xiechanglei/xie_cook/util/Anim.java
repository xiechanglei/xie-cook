package com.xiechanglei.xie_cook.util;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

/** 一些让交互更有趣的小动效 */
public class Anim {
    private static final int MAX_STAGGER = 9;

    /** 列表项依次弹入 */
    public static void staggerIn(View v, int position) {
        int p = Math.min(position, MAX_STAGGER);
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(v.getContext(), 22));
        v.setScaleX(0.97f);
        v.setScaleY(0.97f);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(p * 36L)
                .setDuration(300)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
    }

    /** 从 0 弹到 1 的弹性缩放 */
    public static void pop(View v) {
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.setAlpha(0f);
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(2.4f)).start();
    }

    /** 轻轻晃动，用于提醒快过期的食材 */
    public static void wiggle(View v) {
        v.animate().rotation(-4f).setDuration(70).withEndAction(() ->
                v.animate().rotation(4f).setDuration(110).withEndAction(() ->
                        v.animate().rotation(0f).setDuration(70).start())).start();
    }

    /** 呼吸脉冲，提醒临期 */
    public static void pulse(View v) {
        ValueAnimator anim = ValueAnimator.ofFloat(1f, 1.12f, 1f);
        anim.setDuration(1200);
        anim.setRepeatCount(2);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            v.setScaleX(s);
            v.setScaleY(s);
        });
        anim.start();
    }

    /** 数字滚动递增 */
    public static void countUp(TextView tv, int target) {
        ValueAnimator anim = ValueAnimator.ofInt(0, target);
        anim.setDuration(650);
        anim.setInterpolator(new DecelerateInterpolator(2f));
        anim.addUpdateListener(a -> tv.setText(String.valueOf(a.getAnimatedValue())));
        anim.start();
    }

    /** 进度条平滑动画 */
    public static void animateProgress(ProgressBar pb, int target) {
        ValueAnimator anim = ValueAnimator.ofInt(pb.getProgress(), target);
        anim.setDuration(520);
        anim.setInterpolator(new DecelerateInterpolator(2f));
        anim.addUpdateListener(a -> pb.setProgress((int) a.getAnimatedValue()));
        anim.start();
    }

    /** 淡入并向上浮一点 */
    public static void fadeUp(View v, long delay) {
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(v.getContext(), 14));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(360)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }
}
