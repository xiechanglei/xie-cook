package com.xiechanglei.xie_cook;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DropdownAdapter;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.MediaHelper;
import com.xiechanglei.xie_cook.util.Ui;
import com.xiechanglei.xie_cook.util.Units;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 新建 / 编辑菜谱：封面、配料、调味料、分步骤（可拍照/相册/视频）、营养估算 */
public class AddEditRecipeActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "id";

    private long editId;
    private Recipe editing;
    private String coverPath = "";
    private String selectedDifficulty = "简单";

    private ImageView ivCover;
    private TextView tvCoverEmoji, tvTitle;
    private EditText etTitle, etDesc, etDuration, etServings, etNutrition, etTips;
    private TextInputLayout tilTitle;
    private LinearLayout llIngredients, llSeasonings, llSteps;

    private final List<LineView> ingredientViews = new ArrayList<>();
    private final List<LineView> seasoningViews = new ArrayList<>();
    private final List<StepView> stepViews = new ArrayList<>();
    private ArrayAdapter<String> ingredientAdapter, seasoningAdapter;

    private StepView pendingStep;
    private File pendingCameraFile;
    private Uri pendingCameraUri;
    private ActivityResultLauncher<PickVisualMediaRequest> pickLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<Uri> captureVideoLauncher;

    private static class LineView {
        View row;
        AutoCompleteTextView name;
        EditText amount;
    }

    private static class StepView {
        Recipe.Step step;
        View root;
        EditText text;
        LinearLayout mediaContainer;
        TextView index;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerLaunchers();

        setContentView(R.layout.activity_add_recipe);
        Ui.edgeToEdge(this);
        Ui.applyFormInsets(this, findViewById(R.id.root), findViewById(R.id.scroll));

        editId = getIntent().getLongExtra(EXTRA_ID, 0);
        editing = editId > 0 ? RecipeRepo.get(this, editId) : null;

        bindViews();
        setupDifficultyAndAdapters();

        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
        Ui.pressScale(back);

        View.OnClickListener save = v -> save();
        findViewById(R.id.btnSaveTop).setOnClickListener(save);
        findViewById(R.id.btnSaveBottom).setOnClickListener(save);

        findViewById(R.id.coverBox).setOnClickListener(v -> {
            pendingStep = null;
            launchPick(false);
        });
        findViewById(R.id.btnCoverAlbum).setOnClickListener(v -> {
            pendingStep = null;
            launchPick(false);
        });
        findViewById(R.id.btnCoverCamera).setOnClickListener(v -> launchCamera(null, false));

        findViewById(R.id.btnAddIngredient).setOnClickListener(v ->
                addLine(llIngredients, ingredientViews, false, "", ""));
        findViewById(R.id.btnAddSeasoning).setOnClickListener(v ->
                addLine(llSeasonings, seasoningViews, true, "", ""));
        findViewById(R.id.btnAddStep).setOnClickListener(v -> addStepView(new Recipe.Step()));
        findViewById(R.id.btnEstimate).setOnClickListener(v -> estimateNutrition());

        if (editing != null) fillEditing(editing);
        if (ingredientViews.isEmpty()) addLine(llIngredients, ingredientViews, false, "", "");
        if (seasoningViews.isEmpty()) addLine(llSeasonings, seasoningViews, true, "", "");
        if (stepViews.isEmpty()) addStepView(new Recipe.Step());
    }

    private void registerLaunchers() {
        pickLauncher = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri == null) return;
            String path = MediaHelper.importUri(this, uri);
            if (path.isEmpty()) {
                Toast.makeText(this, "导入失败，换一张试试", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean video = MediaHelper.isVideoPath(path);
            deliverMedia(path, video ? "video" : "image");
        });
        takePictureLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
            if (ok != null && ok && pendingCameraFile != null) {
                deliverMedia(pendingCameraFile.getAbsolutePath(), "image");
            }
            pendingCameraFile = null;
            pendingCameraUri = null;
        });
        captureVideoLauncher = registerForActivityResult(new ActivityResultContracts.CaptureVideo(), ok -> {
            if (ok != null && ok && pendingCameraFile != null) {
                deliverMedia(pendingCameraFile.getAbsolutePath(), "video");
            }
            pendingCameraFile = null;
            pendingCameraUri = null;
        });
    }

    private void bindViews() {
        ivCover = findViewById(R.id.ivCover);
        tvCoverEmoji = findViewById(R.id.tvCoverEmoji);
        tvTitle = findViewById(R.id.tvTitle);
        etTitle = findViewById(R.id.etTitle);
        etDesc = findViewById(R.id.etDesc);
        etDuration = findViewById(R.id.etDuration);
        etServings = findViewById(R.id.etServings);
        etNutrition = findViewById(R.id.etNutrition);
        etTips = findViewById(R.id.etTips);
        tilTitle = findViewById(R.id.tilTitle);
        llIngredients = findViewById(R.id.llIngredients);
        llSeasonings = findViewById(R.id.llSeasonings);
        llSteps = findViewById(R.id.llSteps);
        tvTitle.setText(editing != null ? "编辑菜谱" : "写一道菜谱");
        MaterialButton saveBottom = findViewById(R.id.btnSaveBottom);
        saveBottom.setText(editing != null ? "保存修改" : "保存菜谱");
    }

    private void setupDifficultyAndAdapters() {
        List<String> diffs = new ArrayList<>();
        diffs.add("简单");
        diffs.add("适中");
        diffs.add("有点挑战");
        if (editing != null && editing.difficulty != null && diffs.contains(editing.difficulty)) {
            selectedDifficulty = editing.difficulty;
        }
        ChipGroup chipDifficulty = findViewById(R.id.chipDifficulty);
        Ui.populateChips(chipDifficulty, diffs, selectedDifficulty, idx -> selectedDifficulty = diffs.get(idx));
        if (chipDifficulty.getCheckedChipId() == View.NO_ID) Ui.selectChip(chipDifficulty, selectedDifficulty);

        List<String> ingNames = new ArrayList<>();
        List<String> seaNames = new ArrayList<>();
        Map<String, String> emojiMap = new HashMap<>();
        for (DictItem d : DictRepo.all(this)) {
            emojiMap.put(d.name, d.emoji);
            if ("调味料".equals(d.category)) seaNames.add(d.name);
            else ingNames.add(d.name);
        }
        ingredientAdapter = new DropdownAdapter(this, ingNames, emojiMap);
        seasoningAdapter = new DropdownAdapter(this, seaNames, emojiMap);
    }

    private void fillEditing(Recipe r) {
        coverPath = r.cover == null ? "" : r.cover;
        if (!coverPath.isEmpty()) showCover(coverPath);
        etTitle.setText(r.title);
        etDesc.setText(r.description);
        etDuration.setText(String.valueOf(r.duration));
        etServings.setText(r.servings);
        etNutrition.setText(r.nutrition);
        etTips.setText(r.tips);
        for (Recipe.Line l : r.ingredients) addLine(llIngredients, ingredientViews, false, l.name, l.amount);
        for (Recipe.Line l : r.seasonings) addLine(llSeasonings, seasoningViews, true, l.name, l.amount);
        for (Recipe.Step s : r.steps) addStepView(s);
    }

    private void showCover(String path) {
        ivCover.setVisibility(View.VISIBLE);
        tvCoverEmoji.setVisibility(View.GONE);
        ImageLoader.load(ivCover, path, 900, 600);
    }

    private void launchPick(boolean anyType) {
        PickVisualMediaRequest.Builder builder = new PickVisualMediaRequest.Builder();
        if (anyType) builder.setMediaType(ActivityResultContracts.PickVisualMedia.ImageAndVideo.INSTANCE);
        else builder.setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE);
        pickLauncher.launch(builder.build());
    }

    private void launchCamera(StepView step, boolean video) {
        File f = MediaHelper.newMediaFile(this, video);
        pendingStep = step;
        pendingCameraFile = f;
        pendingCameraUri = MediaHelper.uriFor(this, f);
        if (video) captureVideoLauncher.launch(pendingCameraUri);
        else takePictureLauncher.launch(pendingCameraUri);
    }

    private void deliverMedia(String path, String type) {
        if (pendingStep == null) {
            coverPath = path;
            showCover(path);
            Anim.pop(ivCover);
        } else {
            pendingStep.step.media.add(new Recipe.Media(path, type));
            renderStepMedia(pendingStep);
        }
        pendingStep = null;
    }

    private void addLine(LinearLayout container, List<LineView> list, boolean seasoning, String name, String amount) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_edit_line, container, false);
        LineView lv = new LineView();
        lv.row = row;
        lv.name = row.findViewById(R.id.etLineName);
        lv.amount = row.findViewById(R.id.etLineAmount);
        lv.name.setAdapter(seasoning ? seasoningAdapter : ingredientAdapter);
        Ui.styleDropdown(lv.name);
        lv.name.setDropDownHeight(Ui.dp(this, 220));
        lv.name.setText(name == null ? "" : name);
        lv.amount.setText(amount == null ? "" : amount);
        row.findViewById(R.id.btnRemoveLine).setOnClickListener(v -> {
            container.removeView(row);
            list.remove(lv);
            if (list.isEmpty()) addLine(container, list, seasoning, "", "");
        });
        container.addView(row);
        list.add(lv);
    }

    private void addStepView(Recipe.Step step) {
        View root = LayoutInflater.from(this).inflate(R.layout.item_edit_step, llSteps, false);
        StepView sv = new StepView();
        sv.root = root;
        sv.step = step;
        sv.text = root.findViewById(R.id.etStepText);
        sv.mediaContainer = root.findViewById(R.id.llStepMedia);
        sv.index = root.findViewById(R.id.tvStepIndex);
        sv.text.setText(step.text == null ? "" : step.text);
        root.findViewById(R.id.tvStepRemove).setOnClickListener(v -> {
            llSteps.removeView(root);
            stepViews.remove(sv);
            if (stepViews.isEmpty()) addStepView(new Recipe.Step());
            renumberSteps();
        });
        root.findViewById(R.id.btnStepCamera).setOnClickListener(v -> launchCamera(sv, false));
        root.findViewById(R.id.btnStepAlbum).setOnClickListener(v -> {
            pendingStep = sv;
            launchPick(true);
        });
        root.findViewById(R.id.btnStepVideo).setOnClickListener(v -> launchCamera(sv, true));
        llSteps.addView(root);
        stepViews.add(sv);
        renderStepMedia(sv);
        renumberSteps();
    }

    private void renumberSteps() {
        for (int i = 0; i < stepViews.size(); i++) {
            stepViews.get(i).index.setText(String.valueOf(i + 1));
        }
    }

    private void renderStepMedia(StepView sv) {
        sv.mediaContainer.removeAllViews();
        for (Recipe.Media m : new ArrayList<>(sv.step.media)) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_media_thumb, sv.mediaContainer, false);
            ImageView iv = item.findViewById(R.id.ivMediaThumb);
            TextView play = item.findViewById(R.id.tvMediaPlay);
            boolean video = "video".equals(m.type) || MediaHelper.isVideoPath(m.path);
            if (video) {
                play.setVisibility(View.VISIBLE);
                ImageLoader.loadThumb(iv, m.path, true, 240, 240);
            } else {
                play.setVisibility(View.GONE);
                ImageLoader.load(iv, m.path, 240, 240);
            }
            iv.setOnClickListener(v -> {
                if (video) MediaHelper.playVideo(this, m.path);
            });
            item.findViewById(R.id.btnRemoveMedia).setOnClickListener(v -> {
                sv.step.media.remove(m);
                renderStepMedia(sv);
            });
            sv.mediaContainer.addView(item);
        }
    }

    private void estimateNutrition() {
        double kcal = 0, protein = 0, fat = 0, carb = 0, fiber = 0;
        Set<String> micros = new LinkedHashSet<>();
        int used = 0;
        String coverEmoji = null;
        for (LineView lv : ingredientViews) {
            String name = lv.name.getText().toString().trim();
            String amount = lv.amount.getText().toString().trim();
            if (name.isEmpty() || amount.isEmpty()) continue;
            DictItem d = DictRepo.find(this, name);
            if (d == null) continue;
            double g = Units.textToGrams(amount, d);
            if (g <= 0) continue;
            double f = g / 100.0;
            kcal += d.kcal * f;
            protein += d.protein * f;
            fat += d.fat * f;
            carb += d.carb * f;
            fiber += d.fiber * f;
            if (d.micro != null && !d.micro.trim().isEmpty() && micros.size() < 6) {
                for (String part : d.micro.split("[、,，]")) {
                    String p = part.trim();
                    if (!p.isEmpty() && micros.size() < 6) micros.add(p);
                }
            }
            if (coverEmoji == null && d.emoji != null && !d.emoji.isEmpty()) coverEmoji = d.emoji;
            used++;
        }
        if (used == 0) {
            Toast.makeText(this, "先给配料写上用量（如 2个、200g），才能估算哦", Toast.LENGTH_SHORT).show();
            return;
        }
        String per = etServings.getText().toString().trim();
        double servings = Units.parse(per).value;
        StringBuilder sb = new StringBuilder();
        sb.append("整道菜约 ").append(Units.fmt(kcal)).append(" 千卡");
        if (servings > 0) sb.append("（每份约 ").append(Units.fmt(kcal / servings)).append(" 千卡）");
        sb.append("\n蛋白质 ").append(Units.fmt(protein)).append("g · 脂肪 ").append(Units.fmt(fat))
                .append("g · 碳水 ").append(Units.fmt(carb)).append("g · 膳食纤维 ").append(Units.fmt(fiber)).append("g");
        if (!micros.isEmpty()) sb.append("\n富含：").append(TextUtils.join("、", micros));
        sb.append("\n（按 ").append(used).append(" 种配料估算，可自行补充）");
        etNutrition.setText(sb.toString());
        Anim.fadeUp(findViewById(R.id.tilNutrition), 0);
        if (coverPath.isEmpty() && coverEmoji != null && tvCoverEmoji.getVisibility() == View.VISIBLE) {
            tvCoverEmoji.setText(coverEmoji);
            Anim.pop(tvCoverEmoji);
        }
        Toast.makeText(this, "已根据配料估算营养 ✨", Toast.LENGTH_SHORT).show();
    }

    private void save() {
        String title = etTitle.getText().toString().trim();
        if (title.isEmpty()) {
            tilTitle.setError("给这道菜起个名字吧");
            etTitle.requestFocus();
            return;
        }
        tilTitle.setError(null);

        Recipe r = editing != null ? editing : new Recipe();
        r.title = title;
        r.description = etDesc.getText().toString().trim();
        r.cover = coverPath;
        r.servings = etServings.getText().toString().trim();
        if (r.servings.isEmpty()) r.servings = "2 人份";
        int duration = 30;
        try {
            int d = Integer.parseInt(etDuration.getText().toString().trim());
            if (d > 0) duration = d;
        } catch (Exception ignored) {
        }
        r.duration = duration;
        r.difficulty = selectedDifficulty;
        r.nutrition = etNutrition.getText().toString().trim();
        r.tips = etTips.getText().toString().trim();

        r.ingredients = new ArrayList<>();
        for (LineView lv : ingredientViews) {
            String n = lv.name.getText().toString().trim();
            if (n.isEmpty()) continue;
            r.ingredients.add(new Recipe.Line(n, lv.amount.getText().toString().trim()));
        }
        r.seasonings = new ArrayList<>();
        for (LineView lv : seasoningViews) {
            String n = lv.name.getText().toString().trim();
            if (n.isEmpty()) continue;
            r.seasonings.add(new Recipe.Line(n, lv.amount.getText().toString().trim()));
        }
        r.steps = new ArrayList<>();
        for (StepView sv : stepViews) {
            sv.step.text = sv.text.getText().toString().trim();
            if (sv.step.text.isEmpty() && sv.step.media.isEmpty()) continue;
            Recipe.Step s = new Recipe.Step();
            s.text = sv.step.text;
            s.media = new ArrayList<>(sv.step.media);
            r.steps.add(s);
        }
        if (r.ingredients.isEmpty()) {
            Toast.makeText(this, "至少添加一样配料吧", Toast.LENGTH_SHORT).show();
            return;
        }
        RecipeRepo.save(this, r);
        Toast.makeText(this, editing != null ? "菜谱已更新 ✨" : "菜谱已保存 🎉", Toast.LENGTH_SHORT).show();
        finish();
    }
}
