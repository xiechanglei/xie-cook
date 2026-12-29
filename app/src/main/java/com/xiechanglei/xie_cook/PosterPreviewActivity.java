package com.xiechanglei.xie_cook;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.MediaHelper;
import com.xiechanglei.xie_cook.util.PosterGenerator;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 海报预览：生成全流程长图，支持保存相册与分享 */
public class PosterPreviewActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "id";

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Recipe recipe;
    private Bitmap poster;
    private ImageView ivPoster;
    private View loading;
    private MaterialButton btnSave, btnShare;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poster_preview);
        Ui.edgeToEdge(this);
        Ui.applyVerticalInsets(findViewById(R.id.root));

        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
        Ui.pressScale(back);

        ivPoster = findViewById(R.id.ivPoster);
        loading = findViewById(R.id.posterLoading);
        btnSave = findViewById(R.id.btnSavePoster);
        btnShare = findViewById(R.id.btnSharePoster);

        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        recipe = RecipeRepo.get(this, id);
        if (recipe == null) {
            finish();
            return;
        }

        btnSave.setOnClickListener(v -> savePoster());
        btnShare.setOnClickListener(v -> sharePoster());

        pool.execute(() -> {
            Bitmap bmp = null;
            try {
                bmp = PosterGenerator.generate(recipe);
            } catch (Throwable ignored) {
            }
            final Bitmap result = bmp;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                if (result == null) {
                    Toast.makeText(this, "海报生成失败了", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                poster = result;
                ivPoster.setImageBitmap(result);
                ivPoster.setVisibility(View.VISIBLE);
                Anim.fadeUp(ivPoster, 0);
                btnSave.setEnabled(true);
                btnShare.setEnabled(true);
            });
        });
    }

    private void savePoster() {
        if (poster == null) return;
        btnSave.setEnabled(false);
        pool.execute(() -> {
            boolean ok = MediaHelper.saveBitmapToGallery(this, poster, "我的厨房_" + safeName(recipe.title) + "_" + System.currentTimeMillis());
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                btnSave.setEnabled(true);
                Toast.makeText(this, ok ? "已保存到相册 Pictures/我的厨房 🖼" : "保存失败，再试一次吧", Toast.LENGTH_SHORT).show();
                if (ok) Anim.pop(btnSave);
            });
        });
    }

    private void sharePoster() {
        if (poster == null) return;
        MediaHelper.shareBitmap(this, poster, "xiecook_poster_" + recipe.id);
    }

    private String safeName(String name) {
        if (name == null || name.trim().isEmpty()) return "菜谱";
        return name.trim().replaceAll("[\\\\/:*?\"<>|\\s]", "_");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }
}
