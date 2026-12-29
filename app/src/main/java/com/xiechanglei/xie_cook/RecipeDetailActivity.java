package com.xiechanglei.xie_cook;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.data.ShoppingRepo;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.ShoppingItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.MediaHelper;
import com.xiechanglei.xie_cook.util.Ui;
import com.xiechanglei.xie_cook.util.Units;

import java.util.List;

/** 菜谱详情：储备匹配、配料是否有货、步骤媒体、开始烹饪、生成海报、缺料加采购 */
public class RecipeDetailActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "id";

    private long recipeId;
    private Recipe recipe;

    private ImageView ivCover;
    private TextView tvEmoji, tvTitle, tvDesc, tvMeta;
    private TextView tvMatchEmoji, tvMatchTitle, tvMatchSub, tvIngredientCount;
    private MaterialButton btnAddMissing;
    private LinearLayout llIngredients, llSeasonings, llSteps;
    private View sectionSeasonings, sectionNutrition, sectionTips;
    private TextView tvNutrition, tvTips;
    private ImageButton btnBack, btnEdit, btnDelete, btnShare;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_detail);
        Ui.edgeToEdge(this);

        recipeId = getIntent().getLongExtra(EXTRA_ID, 0);
        recipe = RecipeRepo.get(this, recipeId);
        if (recipe == null) {
            finish();
            return;
        }

        Ui.applyTopInset(findViewById(R.id.detailTopBar));
        Ui.applyBottomInset(findViewById(R.id.detailBottomBar));

        ivCover = findViewById(R.id.ivDetailCover);
        tvEmoji = findViewById(R.id.tvDetailEmoji);
        tvTitle = findViewById(R.id.tvDetailTitle);
        tvDesc = findViewById(R.id.tvDetailDesc);
        tvMeta = findViewById(R.id.tvDetailMeta);
        tvMatchEmoji = findViewById(R.id.tvMatchEmoji);
        tvMatchTitle = findViewById(R.id.tvMatchTitle);
        tvMatchSub = findViewById(R.id.tvMatchSub);
        btnAddMissing = findViewById(R.id.btnAddMissing);
        tvIngredientCount = findViewById(R.id.tvIngredientCount);
        llIngredients = findViewById(R.id.llDetailIngredients);
        llSeasonings = findViewById(R.id.llDetailSeasonings);
        llSteps = findViewById(R.id.llDetailSteps);
        sectionSeasonings = findViewById(R.id.sectionSeasonings);
        sectionNutrition = findViewById(R.id.sectionNutritionDetail);
        sectionTips = findViewById(R.id.sectionTips);
        tvNutrition = findViewById(R.id.tvDetailNutrition);
        tvTips = findViewById(R.id.tvDetailTips);
        btnBack = findViewById(R.id.btnDetailBack);
        btnEdit = findViewById(R.id.btnDetailEdit);
        btnDelete = findViewById(R.id.btnDetailDelete);
        btnShare = findViewById(R.id.btnDetailShare);

        btnBack.setOnClickListener(v -> finish());
        btnEdit.setOnClickListener(v -> {
            Intent i = new Intent(this, AddEditRecipeActivity.class);
            i.putExtra(AddEditRecipeActivity.EXTRA_ID, recipeId);
            startActivity(i);
        });
        btnDelete.setOnClickListener(v -> confirmDelete());
        btnShare.setOnClickListener(v -> {
            Intent i = new Intent(this, LanShareActivity.class);
            i.putExtra(LanShareActivity.EXTRA_RECIPE_ID, recipeId);
            startActivity(i);
        });
        Ui.pressScale(btnShare);
        Ui.pressScale(btnEdit);
        Ui.pressScale(btnDelete);
        findViewById(R.id.btnCook).setOnClickListener(v -> {
            Intent i = new Intent(this, CookActivity.class);
            i.putExtra(CookActivity.EXTRA_ID, recipeId);
            startActivity(i);
        });
        findViewById(R.id.btnPoster).setOnClickListener(v -> {
            Intent i = new Intent(this, PosterPreviewActivity.class);
            i.putExtra(PosterPreviewActivity.EXTRA_ID, recipeId);
            startActivity(i);
        });
        btnAddMissing.setOnClickListener(v -> addMissingToShopping());
        Ui.pressScale(btnBack);

        bind();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (recipeId > 0) {
            Recipe fresh = RecipeRepo.get(this, recipeId);
            if (fresh == null) {
                finish();
                return;
            }
            recipe = fresh;
            bind();
        }
    }

    private void bind() {
        if (recipe.cover != null && !recipe.cover.isEmpty()) {
            ivCover.setVisibility(View.VISIBLE);
            tvEmoji.setVisibility(View.GONE);
            ImageLoader.load(ivCover, recipe.cover, 1000, 700);
        } else {
            ivCover.setVisibility(View.GONE);
            tvEmoji.setVisibility(View.VISIBLE);
            tvEmoji.setText(coverEmoji());
        }

        tvTitle.setText(recipe.title);
        if (recipe.description == null || recipe.description.trim().isEmpty()) {
            tvDesc.setVisibility(View.GONE);
        } else {
            tvDesc.setVisibility(View.VISIBLE);
            tvDesc.setText(recipe.description);
        }
        tvMeta.setText("⏱ " + recipe.duration + " 分钟 · 👥 " + recipe.servings + " · ⭐ " + recipe.difficulty);

        List<StockItem> stock = StockRepo.listAll(this);
        Recommender.Match match = Recommender.analyze(this, recipe, stock);

        if (match.canCook()) {
            tvMatchEmoji.setText("✅");
            tvMatchTitle.setText("现在就能做！");
            tvMatchSub.setText(match.expiringUsed > 0
                    ? "储备充足，还能顺便消耗 " + match.expiringUsed + " 样临期食材"
                    : "储备里的食材和调味料都齐了");
            btnAddMissing.setVisibility(View.GONE);
        } else {
            tvMatchEmoji.setText("🛒");
            int missingCount = match.missingIngredients.size() + match.missingSeasonings.size();
            tvMatchTitle.setText("还差 " + missingCount + " 样");
            StringBuilder sb = new StringBuilder("缺：");
            for (int i = 0; i < match.missingIngredients.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(match.missingIngredients.get(i).name);
            }
            for (String s : match.missingSeasonings) {
                if (!match.missingIngredients.isEmpty() || sb.length() > 2) sb.append("、");
                sb.append(s);
            }
            tvMatchSub.setText(sb.toString());
            tvMatchSub.setMaxLines(2);
            tvMatchSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            btnAddMissing.setVisibility(View.VISIBLE);
        }

        // 配料
        llIngredients.removeAllViews();
        tvIngredientCount.setText(recipe.ingredients.size() + " 样");
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Recipe.Line line : recipe.ingredients) {
            View row = inflater.inflate(R.layout.item_detail_line, llIngredients, false);
            TextView name = row.findViewById(R.id.tvLineName);
            TextView amount = row.findViewById(R.id.tvLineAmount);
            TextView status = row.findViewById(R.id.tvLineStatus);
            name.setText(line.name);
            amount.setText(line.amount == null ? "" : line.amount);
            bindLineStatus(status, line, stock, StockItem.KIND_INGREDIENT);
            llIngredients.addView(row);
        }

        // 调味料
        llSeasonings.removeAllViews();
        if (recipe.seasonings.isEmpty()) {
            sectionSeasonings.setVisibility(View.GONE);
        } else {
            sectionSeasonings.setVisibility(View.VISIBLE);
            for (Recipe.Line line : recipe.seasonings) {
                View row = inflater.inflate(R.layout.item_detail_line, llSeasonings, false);
                TextView name = row.findViewById(R.id.tvLineName);
                TextView amount = row.findViewById(R.id.tvLineAmount);
                TextView status = row.findViewById(R.id.tvLineStatus);
                name.setText(line.name);
                amount.setText(line.amount == null ? "" : line.amount);
                bindLineStatus(status, line, stock, StockItem.KIND_SEASONING);
                llSeasonings.addView(row);
            }
        }

        // 步骤
        llSteps.removeAllViews();
        if (recipe.steps.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("这道菜还没有记录步骤");
            empty.setTextColor(0xFF6B7A73);
            empty.setTextSize(13);
            llSteps.addView(empty);
        } else {
            for (int i = 0; i < recipe.steps.size(); i++) {
                Recipe.Step step = recipe.steps.get(i);
                View item = inflater.inflate(R.layout.item_view_step, llSteps, false);
                ((TextView) item.findViewById(R.id.tvViewStepIndex)).setText(String.valueOf(i + 1));
                ((TextView) item.findViewById(R.id.tvViewStepText)).setText(
                        step.text == null || step.text.isEmpty() ? "（这一步没有文字说明）" : step.text);
                View mediaScroll = item.findViewById(R.id.scrollViewStepMedia);
                LinearLayout mediaBox = item.findViewById(R.id.llViewStepMedia);
                if (step.media.isEmpty()) {
                    mediaScroll.setVisibility(View.GONE);
                } else {
                    mediaScroll.setVisibility(View.VISIBLE);
                    for (Recipe.Media m : step.media) {
                        View mv = inflater.inflate(R.layout.item_view_media, mediaBox, false);
                        ImageView iv = mv.findViewById(R.id.ivViewMedia);
                        TextView play = mv.findViewById(R.id.tvViewMediaPlay);
                        boolean video = "video".equals(m.type) || MediaHelper.isVideoPath(m.path);
                        if (video) {
                            play.setVisibility(View.VISIBLE);
                            ImageLoader.loadThumb(iv, m.path, true, 320, 320);
                        } else {
                            play.setVisibility(View.GONE);
                            ImageLoader.load(iv, m.path, 320, 320);
                        }
                        iv.setOnClickListener(v -> {
                            if (video) MediaHelper.playVideo(this, m.path);
                            else showImagePreview(m.path);
                        });
                        mediaBox.addView(mv);
                    }
                }
                llSteps.addView(item);
                Anim.staggerIn(item, i);
            }
        }

        // 营养
        if (recipe.nutrition == null || recipe.nutrition.trim().isEmpty()) {
            sectionNutrition.setVisibility(View.GONE);
        } else {
            sectionNutrition.setVisibility(View.VISIBLE);
            tvNutrition.setText(recipe.nutrition);
        }

        // 贴士
        if (recipe.tips == null || recipe.tips.trim().isEmpty()) {
            sectionTips.setVisibility(View.GONE);
        } else {
            sectionTips.setVisibility(View.VISIBLE);
            tvTips.setText(recipe.tips);
        }
    }

    private void bindLineStatus(TextView status, Recipe.Line line, List<StockItem> stock, int kind) {
        StockItem si = Recommender.findBest(stock, line.name, kind);
        if (si == null) {
            status.setText("缺");
            Ui.tintBg(status, 0xFFFEF3C7);
            status.setTextColor(0xFF92400E);
        } else {
            DictItem d = DictRepo.find(this, line.name);
            double req = Units.textToGrams(line.amount, d);
            double have = Units.toGrams(si.amount, si.unit, d);
            if (req > 0 && have > 0 && have + 0.001 < req) {
                status.setText("不够");
                Ui.tintBg(status, 0xFFFEF3C7);
                status.setTextColor(0xFF92400E);
            } else {
                status.setText("有");
                Ui.tintBg(status, 0xFFD9F7E8);
                status.setTextColor(0xFF065F3C);
            }
        }
    }

    private String coverEmoji() {
        if (!recipe.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(this, recipe.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }

    private void showImagePreview(String path) {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ImageLoader.load(iv, path, 1080, 1400);
        new MaterialAlertDialogBuilder(this)
                .setView(iv)
                .setPositiveButton("关闭", null)
                .show();
    }

    private void addMissingToShopping() {
        List<StockItem> stock = StockRepo.listAll(this);
        Recommender.Match match = Recommender.analyze(this, recipe, stock);
        int added = 0;
        for (Recipe.Line line : match.missingIngredients) {
            DictItem d = DictRepo.find(this, line.name);
            ShoppingItem s = new ShoppingItem();
            s.name = d != null ? d.name : DictRepo.canonical(line.name);
            s.amount = line.amount == null ? "" : line.amount;
            s.emoji = d != null ? d.emoji : "🥬";
            s.category = d != null ? d.category : "其他";
            s.source = recipe.title;
            ShoppingRepo.addOrMerge(this, s);
            added++;
        }
        for (String name : match.missingSeasonings) {
            DictItem d = DictRepo.find(this, name);
            ShoppingItem s = new ShoppingItem();
            s.name = d != null ? d.name : name;
            s.amount = "适量";
            s.emoji = d != null ? d.emoji : "🧂";
            s.category = "调味料";
            s.source = recipe.title;
            ShoppingRepo.addOrMerge(this, s);
            added++;
        }
        if (added == 0) {
            Toast.makeText(this, "储备已齐，不用采购啦 🎉", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "已把缺的 " + added + " 样加入采购清单 🛒", Toast.LENGTH_SHORT).show();
            btnAddMissing.setText("已加入 ✓");
            Anim.pop(btnAddMissing);
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("删除「" + recipe.title + "」？")
                .setMessage("删除后无法恢复。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("删除", (d, w) -> {
                    RecipeRepo.delete(this, recipeId);
                    finish();
                })
                .show();
    }
}
