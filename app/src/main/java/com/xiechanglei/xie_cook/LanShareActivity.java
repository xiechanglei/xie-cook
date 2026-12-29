package com.xiechanglei.xie_cook;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.net.LanShareManager;
import com.xiechanglei.xie_cook.ui.LanDeviceAdapter;
import com.xiechanglei.xie_cook.ui.ShareRecipeAdapter;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.NamePrompt;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 局域网分享：勾选菜谱（单道或多道）→ 扫描同一 Wi-Fi 下的大厨设备 → 发送并等待对方接收 */
public class LanShareActivity extends AppCompatActivity {
    public static final String EXTRA_RECIPE_ID = "recipeId";

    private final List<Recipe> recipes = new ArrayList<>();
    private final Set<Long> selected = new LinkedHashSet<>();
    private long preId;
    private boolean preApplied = false;

    private TextView tvMyName, tvPickedCount, tvNoRecipes, tvRadarTitle;
    private View radarBox;
    private final ShareRecipeAdapter recipeAdapter = new ShareRecipeAdapter();
    private final LanDeviceAdapter deviceAdapter = new LanDeviceAdapter();

    private AlertDialog sendingDialog;
    private ActivityResultLauncher<String> permLauncher;
    private boolean permRequested = false;

    private final LanShareManager.ScanListener scanListener = devices -> {
        if (isFinishing() || isDestroyed()) return;
        deviceAdapter.setData(devices);
        radarBox.setVisibility(devices.isEmpty() ? View.VISIBLE : View.GONE);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lan_share);
        Ui.edgeToEdge(this);
        preId = getIntent().getLongExtra(EXTRA_RECIPE_ID, 0);

        Ui.applyTopInset(findViewById(R.id.topBar));
        tvMyName = findViewById(R.id.tvMyName);
        tvPickedCount = findViewById(R.id.tvPickedCount);
        tvNoRecipes = findViewById(R.id.tvNoRecipes);
        tvRadarTitle = findViewById(R.id.tvRadarTitle);
        radarBox = findViewById(R.id.radarBox);
        RecyclerView rvRecipes = findViewById(R.id.rvShareRecipes);
        RecyclerView rvDevices = findViewById(R.id.rvDevices);

        permLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                startScan();
            } else {
                tvRadarTitle.setText("还没拿到局域网权限");
                Toast.makeText(this, "没给局域网权限，暂时扫不到附近的大厨 😥", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvEditName).setOnClickListener(v ->
                NamePrompt.show(this, false, this::updateMyName));
        findViewById(R.id.tvRescan).setOnClickListener(v -> {
            permRequested = false;
            LanShareManager.get(this).stopScan(scanListener);
            deviceAdapter.setData(new ArrayList<>());
            radarBox.setVisibility(View.VISIBLE);
            checkPermissionAndScan();
        });
        tvNoRecipes.setOnClickListener(v -> startActivity(new android.content.Intent(this, AddEditRecipeActivity.class)));

        rvRecipes.setLayoutManager(new LinearLayoutManager(this));
        rvRecipes.setNestedScrollingEnabled(false);
        rvRecipes.setAdapter(recipeAdapter);
        recipeAdapter.setListener(r -> {
            if (selected.contains(r.id)) selected.remove(r.id);
            else selected.add(r.id);
            recipeAdapter.setSelected(selected);
            updateCounts();
        });

        rvDevices.setLayoutManager(new LinearLayoutManager(this));
        rvDevices.setNestedScrollingEnabled(false);
        rvDevices.setAdapter(deviceAdapter);
        deviceAdapter.setListener(this::pickDevice);

        Ui.pressScale(findViewById(R.id.btnBack));
        Ui.pressScale(findViewById(R.id.tvEditName));
        Ui.pressScale(findViewById(R.id.tvRescan));

        updateMyName();
        loadRecipes();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMyName();
        loadRecipes();
        checkPermissionAndScan();
    }

    @Override
    protected void onPause() {
        super.onPause();
        LanShareManager.get(this).stopScan(scanListener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LanShareManager.get(this).stopScan(scanListener);
        dismissSending();
    }

    private void updateMyName() {
        tvMyName.setText("我的名号：" + LanShareManager.get(this).displayName());
        tvMyName.requestLayout();
    }

    private void loadRecipes() {
        recipes.clear();
        recipes.addAll(RecipeRepo.list(this, null));
        if (!preApplied && preId > 0) {
            preApplied = true;
            for (Recipe r : recipes) {
                if (r.id == preId) {
                    selected.add(r.id);
                    break;
                }
            }
        }
        List<Long> alive = new ArrayList<>();
        for (Recipe r : recipes) alive.add(r.id);
        selected.retainAll(alive);
        boolean empty = recipes.isEmpty();
        tvNoRecipes.setVisibility(empty ? View.VISIBLE : View.GONE);
        recipeAdapter.setData(recipes);
        recipeAdapter.setSelected(selected);
        updateCounts();
    }

    private void updateCounts() {
        tvPickedCount.setText("已选 " + selected.size() + " 道");
    }

    private void checkPermissionAndScan() {
        if (Build.VERSION.SDK_INT >= 37
                && checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            if (!permRequested) {
                permRequested = true;
                permLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK);
            }
            return;
        }
        startScan();
    }

    private void startScan() {
        tvRadarTitle.setText("正在寻找附近的大厨…");
        LanShareManager.get(this).startScan(scanListener);
    }

    private String nameOf(LanShareManager.Device d) {
        return d.name == null || d.name.isEmpty() ? "神秘大厨" : d.name;
    }

    private void pickDevice(LanShareManager.Device d) {
        if (selected.isEmpty()) {
            Toast.makeText(this, "先在上面勾选要分享的菜谱吧 👆", Toast.LENGTH_SHORT).show();
            Anim.wiggle(tvPickedCount);
            return;
        }
        List<Recipe> chosen = new ArrayList<>();
        for (Recipe r : recipes) {
            if (selected.contains(r.id)) chosen.add(r);
        }
        if (chosen.isEmpty()) return;
        String deviceName = nameOf(d);
        showSending(deviceName, chosen.size());
        LanShareManager.get(this).sendOffer(chosen, d, (accepted, error) -> {
            dismissSending();
            if (isFinishing() || isDestroyed()) return;
            if (error != null) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("没连上「" + deviceName + "」")
                        .setMessage(error)
                        .setNegativeButton("算了", null)
                        .setPositiveButton("再试一次", (dlg, w) -> pickDevice(d))
                        .show();
            } else if (accepted > 0) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("对方收下啦 🎉")
                        .setMessage("「" + deviceName + "」收下了 " + accepted + " 道菜谱，以后 Ta 也能照着做啦")
                        .setPositiveButton("好嘞", null)
                        .show();
            } else {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("这次被婉拒了 😅")
                        .setMessage("「" + deviceName + "」没有收下这些菜谱，换几道拿手菜再试试？")
                        .setPositiveButton("知道了", null)
                        .show();
            }
        });
    }

    private void showSending(String deviceName, int count) {
        dismissSending();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 22);
        box.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 20));

        ProgressBar pb = new ProgressBar(this);
        box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));

        TextView tv = new TextView(this);
        tv.setTextSize(14);
        tv.setTextColor(0xFF1E2A24);
        tv.setLineSpacing(Ui.dp(this, 3), 1f);
        tv.setTypeface(null, Typeface.NORMAL);
        tv.setText("正在递给「" + deviceName + "」" + count + " 道菜谱…\n等对方确认接收");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 14);
        box.addView(tv, lp);

        sendingDialog = new MaterialAlertDialogBuilder(this)
                .setView(box)
                .setCancelable(false)
                .create();
        sendingDialog.show();
    }

    private void dismissSending() {
        if (sendingDialog != null) {
            try {
                sendingDialog.dismiss();
            } catch (Exception ignored) {
            }
            sendingDialog = null;
        }
    }
}
