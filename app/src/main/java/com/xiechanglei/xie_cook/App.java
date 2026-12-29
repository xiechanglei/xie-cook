package com.xiechanglei.xie_cook;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // 数据库与局域网监听在用户同意隐私政策后再初始化（见 MainActivity）
    }
}
