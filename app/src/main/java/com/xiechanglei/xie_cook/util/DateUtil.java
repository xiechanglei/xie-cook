package com.xiechanglei.xie_cook.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DateUtil {
    public static final long DAY = 86400000L;

    public static long startOfDay(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** 两个时间戳是否落在同一个自然日 */
    public static boolean sameDay(long a, long b) {
        return startOfDay(a) == startOfDay(b);
    }

    /** 距离某天还有几天，按自然日计算 */
    public static int daysLeft(long target) {
        long diff = startOfDay(target) - startOfDay(System.currentTimeMillis());
        return (int) Math.round(diff / (double) DAY);
    }

    public static String date(long t) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(t));
    }

    public static String shortDate(long t) {
        return new SimpleDateFormat("MM月dd日", Locale.CHINA).format(new Date(t));
    }

    public static String prettyDate(long t) {
        return new SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(new Date(t));
    }

    public static String weekDay() {
        String[] w = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        Calendar c = Calendar.getInstance();
        return w[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    public static String daysLeftText(int days) {
        if (days < 0) return "已过期 " + (-days) + " 天";
        if (days == 0) return "今天到期";
        if (days == 1) return "明天到期";
        return "还剩 " + days + " 天";
    }

    /** 新鲜度百分比：100 = 刚买，0 = 过期 */
    public static int freshnessPercent(long purchaseDate, int shelfDays) {
        if (shelfDays <= 0) return 0;
        long elapsedDays = Math.round((startOfDay(System.currentTimeMillis()) - startOfDay(purchaseDate)) / (double) DAY);
        int pct = (int) Math.round(100.0 * (shelfDays - elapsedDays) / shelfDays);
        return Math.max(0, Math.min(100, pct));
    }

    public static String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h < 5) return "夜深了";
        if (h < 11) return "早上好";
        if (h < 14) return "中午好";
        if (h < 18) return "下午好";
        return "晚上好";
    }
}
