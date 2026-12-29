package com.xiechanglei.xie_cook;

import android.os.Bundle;
import android.text.Html;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.xiechanglei.xie_cook.util.Ui;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** 隐私政策全文页面 */
public class PrivacyActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy);
        Ui.edgeToEdge(this);
        Ui.applyTopInset(findViewById(R.id.privacyTopBar));
        Ui.applyBottomInset(findViewById(R.id.privacyScroll));

        findViewById(R.id.btnPrivacyBack).setOnClickListener(v -> finish());
        Ui.pressScale(findViewById(R.id.btnPrivacyBack));

        TextView tv = findViewById(R.id.tvPrivacyBody);
        StringBuilder sb = new StringBuilder();
        try (InputStream is = getResources().openRawResource(R.raw.privacy_policy);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception e) {
            sb.append("隐私政策加载失败，请稍后重试。");
        }
        tv.setText(Html.fromHtml(sb.toString(), Html.FROM_HTML_MODE_LEGACY));
    }
}
