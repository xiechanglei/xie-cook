package com.xiechanglei.xie_cook;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.data.ShoppingRepo;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.ShoppingItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.ui.PickRecipeAdapter;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 选择菜谱 -> 根据当前储备智能算出缺料 -> 预览确认后加入采购清单 */
public class ShoppingGenerateActivity extends AppCompatActivity {
    private PickRecipeAdapter adapter;
    private TextView tvSummary;
    private MaterialButton btnGenerate;
    private View pickEmpty;

    private List<Recipe> recipes = new ArrayList<>();
    private List<StockItem> stock = new ArrayList<>();
    private final Map<Long, Recommender.Match> matches = new HashMap<>();
    private final Set<Long> selected = new LinkedHashSet<>();
    private List<Recommender.NeedItem> needs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_generate_shopping);
        Ui.edgeToEdge(this);
        Ui.applyVerticalInsets(findViewById(R.id.root));

        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
        Ui.pressScale(back);

        tvSummary = findViewById(R.id.tvGenSummary);
        btnGenerate = findViewById(R.id.btnGenerate);
        pickEmpty = findViewById(R.id.pickEmpty);

        RecyclerView rv = findViewById(R.id.rvPickRecipes);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PickRecipeAdapter();
        rv.setAdapter(adapter);
        adapter.setListener(this::toggleRecipe);

        findViewById(R.id.btnPickNewRecipe).setOnClickListener(v ->
                startActivity(new Intent(this, AddEditRecipeActivity.class)));
        btnGenerate.setOnClickListener(v -> showPreviewDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void loadData() {
        recipes = RecipeRepo.list(this, "");
        stock = StockRepo.listAll(this);
        matches.clear();
        List<Long> ids = new ArrayList<>();
        for (Recipe r : recipes) {
            matches.put(r.id, Recommender.analyze(this, r, stock));
            ids.add(r.id);
        }
        selected.retainAll(ids);
        boolean empty = recipes.isEmpty();
        pickEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.rvPickRecipes).setVisibility(empty ? View.GONE : View.VISIBLE);
        adapter.setData(recipes, matches, selected);
        recomputeNeeds();
    }

    private void toggleRecipe(Recipe r) {
        if (selected.contains(r.id)) selected.remove(r.id);
        else selected.add(r.id);
        adapter.setSelected(selected);
        recomputeNeeds();
    }

    private void recomputeNeeds() {
        List<Recipe> chosen = new ArrayList<>();
        for (Recipe r : recipes) {
            if (selected.contains(r.id)) chosen.add(r);
        }
        needs = chosen.isEmpty() ? new ArrayList<>() : Recommender.generateNeeds(this, chosen, stock);
        int needCount = 0;
        for (Recommender.NeedItem n : needs) if (n.selected) needCount++;

        if (chosen.isEmpty()) {
            tvSummary.setText("还没选菜谱，勾选想做的菜");
            btnGenerate.setEnabled(false);
            btnGenerate.setAlpha(0.55f);
        } else if (needs.isEmpty()) {
            tvSummary.setText("已选 " + chosen.size() + " 道 · 储备足够，无需采购 🎉");
            btnGenerate.setEnabled(true);
            btnGenerate.setAlpha(1f);
            btnGenerate.setText("看看结果");
        } else {
            tvSummary.setText("已选 " + chosen.size() + " 道 · 需采购 " + needCount + " 样");
            btnGenerate.setEnabled(true);
            btnGenerate.setAlpha(1f);
            btnGenerate.setText("生成采购清单");
        }
    }

    private void showPreviewDialog() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "先勾选想做的菜谱", Toast.LENGTH_SHORT).show();
            return;
        }
        if (needs.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("储备已经足够啦 🎉")
                    .setMessage("这几道菜需要的食材和调味料家里都够，不用采购，直接开做吧！")
                    .setPositiveButton("知道啦", null)
                    .show();
            return;
        }
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_shopping_preview, null);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("根据储备还差 " + needs.size() + " 样")
                .setView(content)
                .setNegativeButton("取消", null)
                .setPositiveButton("加入清单", null)
                .create();
        dialog.setOnShowListener(d -> {
            buildPreviewRows(content.findViewById(R.id.previewList), dialog);
            updatePositiveButton(dialog);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> confirmAdd(dialog));
        });
        dialog.show();
    }

    private void buildPreviewRows(LinearLayout container, AlertDialog dialog) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Recommender.NeedItem n : needs) {
            View row = inflater.inflate(R.layout.item_need_row, container, false);
            TextView check = row.findViewById(R.id.tvNeedCheck);
            TextView emoji = row.findViewById(R.id.tvNeedEmoji);
            TextView name = row.findViewById(R.id.tvNeedName);
            TextView source = row.findViewById(R.id.tvNeedSource);
            emoji.setText(n.emoji == null || n.emoji.isEmpty() ? "🛒" : n.emoji);
            name.setText(n.name + (n.amount == null || n.amount.isEmpty() ? "" : " " + n.amount));
            source.setText(n.reason + (n.source == null || n.source.isEmpty() ? "" : " · 来自 " + n.source));
            applyNeedState(check, name, n.selected);
            row.setOnClickListener(v -> {
                n.selected = !n.selected;
                applyNeedState(check, name, n.selected);
                updatePositiveButton(dialog);
            });
            container.addView(row);
        }
    }

    private void applyNeedState(TextView check, TextView name, boolean on) {
        if (on) {
            check.setBackgroundResource(R.drawable.bg_check_on);
            check.setText("✓");
            check.setTextColor(0xFFFFFFFF);
            name.setAlpha(1f);
        } else {
            check.setBackgroundResource(R.drawable.bg_check_off);
            check.setText("");
            name.setAlpha(0.45f);
        }
    }

    private void updatePositiveButton(AlertDialog dialog) {
        int count = 0;
        for (Recommender.NeedItem n : needs) if (n.selected) count++;
        MaterialButton btn = (MaterialButton) dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (btn != null) {
            btn.setText("加入清单 (" + count + ")");
            btn.setEnabled(count > 0);
        }
        TextView info = dialog.findViewById(R.id.tvPreviewInfo);
        if (info != null) info.setText("点一下可取消不需要采购的项目 · 储备不足的会自动补差额");
    }

    private void confirmAdd(AlertDialog dialog) {
        int added = 0;
        int skipped = 0;
        for (Recommender.NeedItem n : needs) {
            if (!n.selected) {
                skipped++;
                continue;
            }
            ShoppingItem s = new ShoppingItem();
            s.name = n.name;
            s.amount = n.amount == null ? "" : n.amount;
            s.category = n.category == null ? "其他" : n.category;
            s.emoji = n.emoji == null || n.emoji.isEmpty() ? "🛒" : n.emoji;
            s.source = n.source == null ? "" : n.source;
            ShoppingRepo.addOrMerge(this, s);
            added++;
        }
        if (added == 0) {
            Toast.makeText(this, "至少勾选一样要采购的", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "已加入 " + added + " 样到采购清单 🛒", Toast.LENGTH_SHORT).show();
        dialog.dismiss();
        finish();
    }
}
