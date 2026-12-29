package com.xiechanglei.xie_cook;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.xiechanglei.xie_cook.data.ShoppingRepo;
import com.xiechanglei.xie_cook.net.LanShareManager;
import com.xiechanglei.xie_cook.ui.HomeFragment;
import com.xiechanglei.xie_cook.ui.RecipesFragment;
import com.xiechanglei.xie_cook.ui.ShoppingFragment;
import com.xiechanglei.xie_cook.ui.StockFragment;
import com.xiechanglei.xie_cook.util.DonatePrompt;
import com.xiechanglei.xie_cook.util.HeartBurst;
import com.xiechanglei.xie_cook.util.NamePrompt;
import com.xiechanglei.xie_cook.util.PrivacyPolicy;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    public static final int TAB_HOME = R.id.nav_home;
    public static final int TAB_STOCK = R.id.nav_stock;
    public static final int TAB_RECIPES = R.id.nav_recipes;
    public static final int TAB_SHOPPING = R.id.nav_shopping;

    private BottomNavigationView bottomNav;
    private boolean privacyReady = false;
    private final Map<Integer, Fragment> fragments = new HashMap<>();
    private final ActivityResultLauncher<String> localNetLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) LanShareManager.get(this).start();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.edgeToEdge(this);
        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottomNav);
        Ui.applyImeInsets(findViewById(R.id.mainRoot));
        Ui.applyBottomNavInset(bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_donate) {
                // 打赏不切换页面，弹窗展示赞赏码，保存后比心动画
                DonatePrompt.show(this, () -> HeartBurst.play(this));
                return false;
            }
            showTab(item.getItemId());
            return true;
        });
        bottomNav.setOnItemReselectedListener(item -> {
        });
        // 首次启动先弹隐私政策，同意前不加载数据、不申请权限、不启动局域网监听
        if (PrivacyPolicy.isAgreed(this)) {
            startAfterConsent();
        } else {
            PrivacyPolicy.showDialog(this, this::startAfterConsent);
        }
    }

    private void startAfterConsent() {
        privacyReady = true;
        showTab(TAB_HOME);
        refreshBadge();
        askChefSetup();
    }

    /** 首次启动先诙谐地让用户起个名号，再申请局域网权限（Android 17+） */
    private void askChefSetup() {
        LanShareManager lan = LanShareManager.get(this);
        if (!lan.hasChefName()) {
            NamePrompt.show(this, true, this::requestLocalNet);
        } else {
            requestLocalNet();
        }
    }

    private void requestLocalNet() {
        if (Build.VERSION.SDK_INT >= 37
                && checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            localNetLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK);
        } else {
            LanShareManager.get(this).start();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!privacyReady) return;
        refreshBadge();
        String pendingOffer = LanShareManager.get(this).firstPendingOfferId();
        if (pendingOffer != null) {
            Intent i = new Intent(this, ReceiveShareActivity.class);
            i.putExtra(ReceiveShareActivity.EXTRA_OFFER_ID, pendingOffer);
            startActivity(i);
        }
    }

    public void switchTab(int id) {
        if (bottomNav.getSelectedItemId() == id) {
            showTab(id);
        } else {
            bottomNav.setSelectedItemId(id);
        }
    }

    private Fragment create(int id) {
        if (id == TAB_STOCK) return new StockFragment();
        if (id == TAB_RECIPES) return new RecipesFragment();
        if (id == TAB_SHOPPING) return new ShoppingFragment();
        return new HomeFragment();
    }

    private void showTab(int id) {
        String tag = "tab_" + id;
        Fragment target = getSupportFragmentManager().findFragmentByTag(tag);
        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();
        tx.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);
        if (target == null) {
            target = create(id);
            tx.add(R.id.container, target, tag);
        }
        fragments.put(id, target);
        for (Fragment f : getSupportFragmentManager().getFragments()) {
            if (f != null && f != target && !f.isHidden()) tx.hide(f);
        }
        if (target.isAdded() && target.isHidden()) tx.show(target);
        tx.commitAllowingStateLoss();
    }

    /** 刷新底部采购角标 */
    public void refreshBadge() {
        int pending = ShoppingRepo.pendingCount(this);
        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_shopping);
        badge.setBackgroundColor(0xFFE5484D);
        badge.setBadgeTextColor(0xFFFFFFFF);
        if (pending > 0) {
            badge.setNumber(pending);
            badge.setVisible(true);
        } else {
            badge.setVisible(false);
        }
    }
}
