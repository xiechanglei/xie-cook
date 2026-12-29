package com.xiechanglei.xie_cook;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.IngredientLibrary;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.DropdownAdapter;
import com.xiechanglei.xie_cook.util.ImageLoader;
import com.xiechanglei.xie_cook.util.MediaHelper;
import com.xiechanglei.xie_cook.util.Ui;
import com.xiechanglei.xie_cook.util.Units;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 录入 / 编辑储备：输入名称自动从词典带入营养与储藏建议，用户修改后会沉淀到词典 */
public class AddEditStockActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_KIND = "kind";

    private int kind = StockItem.KIND_INGREDIENT;
    private long editId = 0;
    private StockItem editing;
    private DictItem currentDict;
    private String lastAutoName = "";
    private String selectedCategory = "其他";
    private String selectedStorage = "冷藏";
    private long purchaseDate;

    private TextInputLayout tilName, tilAmount, tilUnit, tilPurchaseDate, tilShelfDays, tilNote;
    private AutoCompleteTextView etName;
    private EditText etAmount, etUnit, etDate, etShelfDays, etNote;
    private EditText etKcal, etProtein, etFat, etCarb, etFiber, etMicro;
    private TextView tvTitle, tvAutoHint, tvPreviewEmoji, tvPreviewText, tvPreviewSub;
    private ImageView ivPreviewPhoto;
    private View boxPreviewPhoto, btnStockPhoto;
    private ChipGroup chipStorage, chipCategory;
    private View layoutCategory, sectionNutrition, cardPreview;
    private ProgressBar pbPreview;
    private String photoPath = "";
    private File pendingCameraFile;
    private ActivityResultLauncher<PickVisualMediaRequest> pickLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerPhotoLaunchers();
        setContentView(R.layout.activity_add_stock);
        Ui.edgeToEdge(this);
        Ui.applyFormInsets(this, findViewById(R.id.root), findViewById(R.id.scroll));

        kind = getIntent().getIntExtra(EXTRA_KIND, StockItem.KIND_INGREDIENT);
        editId = getIntent().getLongExtra(EXTRA_ID, 0);
        purchaseDate = DateUtil.startOfDay(System.currentTimeMillis());

        bindViews();
        setupChips();
        setupNameInput();
        setupDateAndPreview();
        setupPhoto();

        if (editId > 0) {
            editing = StockRepo.get(this, editId);
            if (editing != null) {
                kind = editing.kind;
                fillEditing(editing);
            }
        }
        if (editing == null) {
            applyKindDefaults();
        }
        updateHeader();
        updatePreview();

        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
        MaterialButton save = findViewById(R.id.btnSave);
        MaterialButton saveBottom = findViewById(R.id.btnSaveBottom);
        View.OnClickListener doSave = v -> save();
        save.setOnClickListener(doSave);
        saveBottom.setOnClickListener(doSave);
        Ui.pressScale(back);
    }

    private void bindViews() {
        tilName = findViewById(R.id.tilName);
        tilAmount = findViewById(R.id.tilAmount);
        tilUnit = findViewById(R.id.tilUnit);
        tilPurchaseDate = findViewById(R.id.tilPurchaseDate);
        tilShelfDays = findViewById(R.id.tilShelfDays);
        tilNote = findViewById(R.id.tilNote);
        etName = findViewById(R.id.etName);
        etAmount = findViewById(R.id.etAmount);
        etUnit = findViewById(R.id.etUnit);
        etDate = findViewById(R.id.etDate);
        etShelfDays = findViewById(R.id.etShelfDays);
        etNote = findViewById(R.id.etNote);
        etKcal = findViewById(R.id.etKcal);
        etProtein = findViewById(R.id.etProtein);
        etFat = findViewById(R.id.etFat);
        etCarb = findViewById(R.id.etCarb);
        etFiber = findViewById(R.id.etFiber);
        etMicro = findViewById(R.id.etMicro);
        tvTitle = findViewById(R.id.tvTitle);
        tvAutoHint = findViewById(R.id.tvAutoHint);
        tvPreviewEmoji = findViewById(R.id.tvPreviewEmoji);
        ivPreviewPhoto = findViewById(R.id.ivPreviewPhoto);
        boxPreviewPhoto = findViewById(R.id.boxPreviewPhoto);
        btnStockPhoto = findViewById(R.id.btnStockPhoto);
        tvPreviewText = findViewById(R.id.tvPreviewText);
        tvPreviewSub = findViewById(R.id.tvPreviewSub);
        chipStorage = findViewById(R.id.chipStorage);
        chipCategory = findViewById(R.id.chipCategory);
        layoutCategory = findViewById(R.id.layoutCategory);
        sectionNutrition = findViewById(R.id.sectionNutrition);
        cardPreview = findViewById(R.id.cardPreview);
        pbPreview = findViewById(R.id.pbPreview);
    }

    private void setupChips() {
        List<String> storages = Arrays.asList(IngredientLibrary.storages());
        Ui.populateChips(chipStorage, storages, selectedStorage, idx -> {
            selectedStorage = storages.get(idx);
            updatePreview();
        });

        List<String> cats = new ArrayList<>();
        for (String c : IngredientLibrary.categories()) {
            if (!"调味料".equals(c)) cats.add(c);
        }
        Ui.populateChips(chipCategory, cats, selectedCategory, idx -> {
            selectedCategory = cats.get(idx);
            updatePreview();
        });
    }

    private void setupNameInput() {
        List<String> names = DictRepo.names(this);
        Map<String, String> emojiMap = new HashMap<>();
        for (DictItem d : DictRepo.all(this)) emojiMap.put(d.name, d.emoji);
        ArrayAdapter<String> adapter = new DropdownAdapter(this, names, emojiMap);
        etName.setAdapter(adapter);
        Ui.styleDropdown(etName);
        etName.setDropDownHeight(Ui.dp(this, 260));
        etName.setOnItemClickListener((parent, view, position, id) -> {
            String pick = (String) parent.getItemAtPosition(position);
            lastAutoName = pick;
            DictItem d = exactDict(pick);
            if (d != null) applyDict(d);
        });
        etName.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && etName.getText().toString().trim().isEmpty()) etName.showDropDown();
        });
        etName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String n = s.toString().trim();
                tilName.setError(null);
                if (n.isEmpty()) {
                    tvPreviewEmoji.setText(suggestionEmoji());
                    return;
                }
                if (n.equals(lastAutoName)) return;
                DictItem d = exactDict(n);
                if (d != null) {
                    lastAutoName = n;
                    applyDict(d);
                } else {
                    tvPreviewEmoji.setText(Ui.defaultEmoji(kind == StockItem.KIND_SEASONING ? "调味料" : selectedCategory));
                }
            }
        });
    }

    private void registerPhotoLaunchers() {
        pickLauncher = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri == null) return;
            String path = MediaHelper.importUri(this, uri);
            if (path.isEmpty()) {
                Toast.makeText(this, "导入失败，换一张试试", Toast.LENGTH_SHORT).show();
                return;
            }
            photoPath = path;
            renderPhoto();
            Anim.pop(boxPreviewPhoto);
        });
        takePictureLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
            if (ok != null && ok && pendingCameraFile != null && pendingCameraFile.exists()) {
                photoPath = pendingCameraFile.getAbsolutePath();
                renderPhoto();
                Anim.pop(boxPreviewPhoto);
            }
            pendingCameraFile = null;
        });
    }

    private void setupPhoto() {
        View.OnClickListener open = v -> showPhotoOptions();
        boxPreviewPhoto.setOnClickListener(open);
        btnStockPhoto.setOnClickListener(open);
        Ui.pressScale(boxPreviewPhoto);
        Ui.pressScale(btnStockPhoto);
        renderPhoto();
    }

    private void showPhotoOptions() {
        String n = etName.getText().toString().trim();
        List<String> opts = new ArrayList<>();
        opts.add("📷 拍张照片");
        opts.add("🖼 从相册选");
        if (!photoPath.isEmpty()) opts.add("🗑 移除照片");
        new MaterialAlertDialogBuilder(this)
                .setTitle(n.isEmpty() ? "给它留个影" : "给「" + n + "」留个影")
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        File f = MediaHelper.newMediaFile(this, false);
                        pendingCameraFile = f;
                        takePictureLauncher.launch(MediaHelper.uriFor(this, f));
                    } else if (which == 1) {
                        pickLauncher.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build());
                    } else {
                        photoPath = "";
                        renderPhoto();
                    }
                })
                .show();
    }

    private void renderPhoto() {
        if (photoPath != null && !photoPath.isEmpty()) {
            ivPreviewPhoto.setVisibility(View.VISIBLE);
            tvPreviewEmoji.setVisibility(View.GONE);
            ImageLoader.load(ivPreviewPhoto, photoPath, 220, 220);
        } else {
            ivPreviewPhoto.setVisibility(View.GONE);
            tvPreviewEmoji.setVisibility(View.VISIBLE);
        }
    }

    private void setupDateAndPreview() {
        etDate.setOnClickListener(v -> pickDate());
        etShelfDays.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updatePreview();
            }
        });
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(purchaseDate);
        DatePickerDialog dlg = new DatePickerDialog(this, (view, y, m, d) -> {
            Calendar sel = Calendar.getInstance();
            sel.set(y, m, d, 0, 0, 0);
            sel.set(Calendar.MILLISECOND, 0);
            purchaseDate = sel.getTimeInMillis();
            etDate.setText(DateUtil.date(purchaseDate));
            updatePreview();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dlg.show();
    }

    private DictItem exactDict(String name) {
        String n = DictRepo.canonical(name);
        if (n.isEmpty()) return null;
        for (DictItem d : DictRepo.all(this)) {
            if (d.name.equals(n)) return d;
        }
        return null;
    }

    /** 从词典带入营养、储藏方式、保质期 */
    private void applyDict(DictItem d) {
        currentDict = d;
        if (!d.name.isEmpty()) {
            tvPreviewEmoji.setText(d.emoji == null || d.emoji.isEmpty() ? Ui.defaultEmoji(d.category) : d.emoji);
        }
        if (kind == StockItem.KIND_INGREDIENT) {
            if (d.category != null && !d.category.isEmpty() && !"调味料".equals(d.category)) {
                selectedCategory = d.category;
                Ui.selectChip(chipCategory, d.category);
            }
        }
        if (d.storage != null && !d.storage.isEmpty()) {
            selectedStorage = d.storage;
            Ui.selectChip(chipStorage, d.storage);
        }
        if (d.unit != null && !d.unit.isEmpty()) etUnit.setText(d.unit);
        if (d.shelfDays > 0) etShelfDays.setText(String.valueOf(d.shelfDays));
        if (kind == StockItem.KIND_INGREDIENT) {
            setNum(etKcal, d.kcal);
            setNum(etProtein, d.protein);
            setNum(etFat, d.fat);
            setNum(etCarb, d.carb);
            setNum(etFiber, d.fiber);
            etMicro.setText(d.micro == null ? "" : d.micro);
        }
        tvAutoHint.setVisibility(View.VISIBLE);
        Anim.fadeUp(tvAutoHint, 0);
        tvAutoHint.setText(d.builtin
                ? "✨ 已从食材词典带入「" + d.name + "」的营养与储藏建议，可按实际修改"
                : "✨ 已带入你之前保存的「" + d.name + "」记录，可按实际修改");
        updatePreview();
    }

    private void applyKindDefaults() {
        if (kind == StockItem.KIND_SEASONING) {
            selectedCategory = "调味料";
            selectedStorage = "常温";
            Ui.selectChip(chipStorage, "常温");
            etUnit.setText("瓶");
            etShelfDays.setText("365");
            sectionNutrition.setVisibility(View.GONE);
            layoutCategory.setVisibility(View.GONE);
        } else {
            Ui.selectChip(chipCategory, "其他");
            Ui.selectChip(chipStorage, "冷藏");
            etShelfDays.setText("7");
            etUnit.setText("个");
        }
        etDate.setText(DateUtil.date(purchaseDate));
        etAmount.setText("1");
        tvPreviewEmoji.setText(Ui.defaultEmoji(selectedCategory));
    }

    private void fillEditing(StockItem s) {
        photoPath = s.photo == null ? "" : s.photo;
        renderPhoto();
        etName.setText(s.name);
        lastAutoName = s.name;
        currentDict = exactDict(s.name);
        etAmount.setText(Units.fmt(s.amount));
        etUnit.setText(s.unit);
        etDate.setText(DateUtil.date(s.purchaseDate));
        purchaseDate = DateUtil.startOfDay(s.purchaseDate);
        etShelfDays.setText(String.valueOf(s.shelfDays));
        etNote.setText(s.note);
        selectedStorage = s.storage == null || s.storage.isEmpty() ? "冷藏" : s.storage;
        Ui.selectChip(chipStorage, selectedStorage);
        if (kind == StockItem.KIND_SEASONING) {
            selectedCategory = "调味料";
            sectionNutrition.setVisibility(View.GONE);
            layoutCategory.setVisibility(View.GONE);
        } else {
            selectedCategory = s.category == null || s.category.isEmpty() ? "其他" : s.category;
            Ui.selectChip(chipCategory, selectedCategory);
            // 营养拆回各字段（来自搜索匹配的词典值优先，其次保留原文本）
            if (currentDict != null) {
                setNum(etKcal, currentDict.kcal);
                setNum(etProtein, currentDict.protein);
                setNum(etFat, currentDict.fat);
                setNum(etCarb, currentDict.carb);
                setNum(etFiber, currentDict.fiber);
                etMicro.setText(currentDict.micro == null ? "" : currentDict.micro);
            } else if (s.nutrients != null && !s.nutrients.isEmpty()) {
                etMicro.setText(s.nutrients);
            }
        }
        if (currentDict != null && currentDict.emoji != null) tvPreviewEmoji.setText(currentDict.emoji);
        else tvPreviewEmoji.setText(s.emoji == null || s.emoji.isEmpty() ? Ui.defaultEmoji(selectedCategory) : s.emoji);
        tvAutoHint.setVisibility(View.GONE);
    }

    private void updateHeader() {
        if (editing != null) {
            tvTitle.setText(kind == StockItem.KIND_SEASONING ? "编辑调味料" : "编辑食材");
        } else {
            tvTitle.setText(kind == StockItem.KIND_SEASONING ? "记录调味料" : "记录食材");
        }
    }

    private String suggestionEmoji() {
        if (currentDict != null) return currentDict.emoji;
        return Ui.defaultEmoji(kind == StockItem.KIND_SEASONING ? "调味料" : selectedCategory);
    }

    private int shelfDaysValue() {
        try {
            int v = Integer.parseInt(etShelfDays.getText().toString().trim());
            return v > 0 ? v : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private void updatePreview() {
        int days = shelfDaysValue();
        long expiry = purchaseDate + (days > 0 ? days : 7) * DateUtil.DAY;
        int left = DateUtil.daysLeft(expiry);
        String storage = selectedStorage == null || selectedStorage.isEmpty() ? "冷藏" : selectedStorage;
        tvPreviewText.setText("预计 " + DateUtil.shortDate(expiry) + " 到期");
        tvPreviewSub.setText(storage + " · " + DateUtil.daysLeftText(left) + " · 可存 " + (days > 0 ? days : "--") + " 天");
        int color = Ui.statusColor(left);
        tvPreviewSub.setTextColor(color);
        int progress = DateUtil.freshnessPercent(purchaseDate, days > 0 ? days : 7);
        pbPreview.setProgressTintList(ColorStateList.valueOf(color));
        Anim.animateProgress(pbPreview, progress);
        if (etName.getText().toString().trim().isEmpty()) {
            tvPreviewEmoji.setText(Ui.defaultEmoji(kind == StockItem.KIND_SEASONING ? "调味料" : selectedCategory));
        }
    }

    private void save() {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            tilName.setError("先给食材起个名字吧");
            etName.requestFocus();
            return;
        }
        tilName.setError(null);
        String amountStr = etAmount.getText().toString().trim();
        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (Exception e) {
            amount = 0;
        }
        if (amount <= 0) {
            tilAmount.setError("数量要大于 0");
            etAmount.requestFocus();
            return;
        }
        tilAmount.setError(null);
        int days = shelfDaysValue();
        if (days <= 0) days = currentDict != null && currentDict.shelfDays > 0 ? currentDict.shelfDays : 7;
        String unit = etUnit.getText().toString().trim();
        if (unit.isEmpty()) unit = kind == StockItem.KIND_SEASONING ? "瓶" : "个";
        String category = kind == StockItem.KIND_SEASONING ? "调味料" : selectedCategory;
        String storage = selectedStorage == null || selectedStorage.isEmpty() ? "冷藏" : selectedStorage;
        String emoji = currentDict != null && currentDict.emoji != null && !currentDict.emoji.isEmpty()
                ? currentDict.emoji : Ui.defaultEmoji(category);

        double kcal = num(etKcal), protein = num(etProtein), fat = num(etFat), carb = num(etCarb), fiber = num(etFiber);
        String micro = etMicro.getText().toString().trim();
        String nutrients;
        if (kind == StockItem.KIND_SEASONING) {
            nutrients = currentDict != null && currentDict.hasNutrition() ? currentDict.nutrientText() : "";
        } else {
            nutrients = nutrientString(kcal, protein, fat, carb, fiber, micro);
        }

        StockItem item = editing != null ? editing : new StockItem();
        item.kind = kind;
        item.name = name;
        item.emoji = emoji;
        item.photo = photoPath;
        item.category = category;
        item.amount = amount;
        item.unit = unit;
        item.storage = storage;
        item.purchaseDate = purchaseDate;
        item.shelfDays = days;
        item.nutrients = nutrients;
        item.note = etNote.getText().toString().trim();
        StockRepo.save(this, item);

        // 沉淀到用户词典：下次录入同名食材自动带入
        DictItem d = new DictItem();
        d.name = name;
        d.emoji = emoji;
        d.category = category;
        d.unit = unit;
        d.storage = storage;
        d.shelfDays = days;
        d.kcal = kcal;
        d.protein = protein;
        d.fat = fat;
        d.carb = carb;
        d.fiber = fiber;
        d.micro = micro;
        d.pieceWeight = currentDict != null ? currentDict.pieceWeight : 0;
        d.builtin = false;
        DictRepo.saveUser(this, d);

        Toast.makeText(this, editing != null ? "已更新 ✨" : "已存入储备 ✨", Toast.LENGTH_SHORT).show();
        finish();
    }

    private String nutrientString(double kcal, double protein, double fat, double carb, double fiber, String micro) {
        StringBuilder sb = new StringBuilder();
        if (kcal > 0) sb.append("热量 ").append(Units.fmt(kcal)).append("千卡");
        if (protein > 0) sb.append(sb.length() > 0 ? " · " : "").append("蛋白质 ").append(Units.fmt(protein)).append("g");
        if (fat > 0) sb.append(sb.length() > 0 ? " · " : "").append("脂肪 ").append(Units.fmt(fat)).append("g");
        if (carb > 0) sb.append(sb.length() > 0 ? " · " : "").append("碳水 ").append(Units.fmt(carb)).append("g");
        if (fiber > 0) sb.append(sb.length() > 0 ? " · " : "").append("膳食纤维 ").append(Units.fmt(fiber)).append("g");
        if (!micro.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(micro);
        }
        return sb.toString();
    }

    private double num(EditText et) {
        try {
            return Double.parseDouble(et.getText().toString().trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private void setNum(EditText et, double v) {
        et.setText(v > 0 ? Units.fmt(v) : "");
    }
}
