package com.xiechanglei.xie_cook;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.MediaHelper;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** 跟做模式：一步一步来，支持步骤图片和视频 */
public class CookActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "id";

    private Recipe recipe;
    private final List<Recipe.Step> steps = new ArrayList<>();
    private int index = 0;

    private TextView tvTitle, tvProgress, tvStepText, tvEmoji, tvPlay;
    private ImageView ivMedia;
    private ProgressBar pbProgress;
    private ScrollView cookScroll;
    private HorizontalScrollView mediaScroll;
    private LinearLayout llMedia;
    private MaterialButton btnPrev, btnNext;
    private View cookContent;

    private final List<View> thumbViews = new ArrayList<>();
    private int currentMediaIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cook);
        Ui.edgeToEdge(this);
        Ui.applyVerticalInsets(findViewById(R.id.cookRoot));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        recipe = RecipeRepo.get(this, id);
        if (recipe == null) {
            finish();
            return;
        }
        if (recipe.steps.isEmpty()) {
            Recipe.Step dummy = new Recipe.Step();
            dummy.text = "这道菜还没有记录步骤，按自己的节奏来，开动吧！";
            steps.add(dummy);
        } else {
            steps.addAll(recipe.steps);
        }

        tvTitle = findViewById(R.id.tvCookTitle);
        tvProgress = findViewById(R.id.tvCookProgress);
        tvStepText = findViewById(R.id.tvCookStepText);
        tvEmoji = findViewById(R.id.tvCookEmoji);
        tvPlay = findViewById(R.id.tvCookMediaPlay);
        ivMedia = findViewById(R.id.ivCookMedia);
        pbProgress = findViewById(R.id.pbCook);
        cookScroll = findViewById(R.id.cookScroll);
        mediaScroll = findViewById(R.id.cookMediaScroll);
        llMedia = findViewById(R.id.llCookMedia);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        cookContent = findViewById(R.id.cookContent);

        tvTitle.setText(recipe.title);
        ImageButton back = findViewById(R.id.btnCookBack);
        back.setOnClickListener(v -> finish());
        Ui.pressScale(back);

        btnPrev.setOnClickListener(v -> {
            if (index > 0) showStep(index - 1, false);
        });
        btnNext.setOnClickListener(v -> {
            if (index < steps.size() - 1) {
                Anim.pop(btnNext);
                showStep(index + 1, true);
            } else {
                finishCooking();
            }
        });
        ivMedia.setOnClickListener(v -> openCurrentMedia());
        tvPlay.setOnClickListener(v -> openCurrentMedia());

        showStep(0, false);
    }

    private void showStep(int newIndex, boolean forward) {
        index = newIndex;
        Recipe.Step step = steps.get(index);
        tvProgress.setText((index + 1) + " / " + steps.size());
        int percent = (int) Math.round(100.0 * (index + 1) / steps.size());
        Anim.animateProgress(pbProgress, percent);

        tvStepText.setText(step.text == null || step.text.trim().isEmpty() ? "（按自己的节奏来）" : step.text);

        buildMedia(step);

        btnPrev.setEnabled(index > 0);
        btnPrev.setAlpha(index > 0 ? 1f : 0.4f);
        btnNext.setText(index == steps.size() - 1 ? "完成烹饪 🎉" : "下一步");

        // 切换动效
        cookScroll.scrollTo(0, 0);
        cookContent.animate().cancel();
        float offset = Ui.dp(this, forward ? 26 : -26);
        cookContent.setAlpha(0f);
        cookContent.setTranslationX(offset);
        cookContent.animate().alpha(1f).translationX(0f).setDuration(280)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    private void buildMedia(Recipe.Step step) {
        thumbViews.clear();
        llMedia.removeAllViews();
        currentMediaIndex = 0;
        if (step.media.isEmpty()) {
            ivMedia.setVisibility(View.GONE);
            tvPlay.setVisibility(View.GONE);
            mediaScroll.setVisibility(View.GONE);
            tvEmoji.setVisibility(View.VISIBLE);
            tvEmoji.setText(recipeEmoji());
            return;
        }
        tvEmoji.setVisibility(View.GONE);
        mediaScroll.setVisibility(step.media.size() > 1 ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < step.media.size(); i++) {
            final int pos = i;
            Recipe.Media m = step.media.get(i);
            View tv = inflater.inflate(R.layout.item_cook_thumb, llMedia, false);
            ImageView thumb = tv.findViewById(R.id.ivCookThumb);
            TextView play = tv.findViewById(R.id.tvCookThumbPlay);
            boolean video = "video".equals(m.type) || MediaHelper.isVideoPath(m.path);
            if (video) {
                play.setVisibility(View.VISIBLE);
                ImageLoader.loadThumb(thumb, m.path, true, 160, 160);
            } else {
                play.setVisibility(View.GONE);
                ImageLoader.load(thumb, m.path, 160, 160);
            }
            tv.setOnClickListener(v -> showMedia(pos));
            llMedia.addView(tv);
            thumbViews.add(tv);
        }
        showMedia(0);
    }

    private void showMedia(int pos) {
        if (index < 0 || index >= steps.size()) return;
        List<Recipe.Media> media = steps.get(index).media;
        if (media.isEmpty() || pos < 0 || pos >= media.size()) return;
        currentMediaIndex = pos;
        Recipe.Media m = media.get(pos);
        boolean video = "video".equals(m.type) || MediaHelper.isVideoPath(m.path);
        tvEmoji.setVisibility(View.GONE);
        ivMedia.setVisibility(View.VISIBLE);
        tvPlay.setVisibility(video ? View.VISIBLE : View.GONE);
        if (video) ImageLoader.loadThumb(ivMedia, m.path, true, 900, 900);
        else ImageLoader.load(ivMedia, m.path, 900, 900);
        ivMedia.animate().alpha(0f).setDuration(120).withEndAction(
                () -> ivMedia.animate().alpha(1f).setDuration(200).start()).start();
        for (int i = 0; i < thumbViews.size(); i++) {
            thumbViews.get(i).setAlpha(i == pos ? 1f : 0.45f);
        }
    }

    private void openCurrentMedia() {
        if (index < 0 || index >= steps.size()) return;
        List<Recipe.Media> media = steps.get(index).media;
        if (media.isEmpty() || currentMediaIndex >= media.size()) return;
        Recipe.Media m = media.get(currentMediaIndex);
        boolean video = "video".equals(m.type) || MediaHelper.isVideoPath(m.path);
        if (video) {
            MediaHelper.playVideo(this, m.path);
        } else {
            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ImageLoader.load(iv, m.path, 1080, 1400);
            new MaterialAlertDialogBuilder(this).setView(iv).setPositiveButton("关闭", null).show();
        }
    }

    private String recipeEmoji() {
        if (recipe.ingredients != null && !recipe.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(this, recipe.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }

    private void finishCooking() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("🎉 开饭啦！")
                .setMessage("「" + recipe.title + "」做好啦，生成一张全流程海报记录一下吧～")
                .setNegativeButton("先不用", (d, w) -> finish())
                .setPositiveButton("生成海报", (d, w) -> {
                    Intent i = new Intent(this, PosterPreviewActivity.class);
                    i.putExtra(PosterPreviewActivity.EXTRA_ID, recipe.id);
                    startActivity(i);
                    finish();
                })
                .show();
    }
}
