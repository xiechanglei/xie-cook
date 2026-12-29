package com.xiechanglei.xie_cook;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.net.LanShareManager;
import com.xiechanglei.xie_cook.ui.LanDeviceAdapter;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 收到附近大厨的菜谱分享：可逐道选择收下/婉拒，也可全部接受或全部拒绝 */
public class ReceiveShareActivity extends AppCompatActivity {
    public static final String EXTRA_OFFER_ID = "offer_id";

    private String offerId;
    private LanShareManager.Offer offer;
    private boolean[] acceptedFlags;
    private MaterialButton btnConfirm;
    private boolean responded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receive_share);
        Ui.edgeToEdge(this);
        Ui.applyTopInset(findViewById(R.id.receiveTop));
        Ui.applyBottomInset(findViewById(R.id.receiveBottom));

        offerId = getIntent().getStringExtra(EXTRA_OFFER_ID);
        LanShareManager lan = LanShareManager.get(this);
        offer = offerId == null ? null : lan.getOffer(offerId);
        if (offer == null || offer.recipes.isEmpty() || !lan.claimOffer(offerId)) {
            Toast.makeText(this, "这次分享已经失效啦", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        acceptedFlags = new boolean[offer.recipes.size()];
        Arrays.fill(acceptedFlags, true);

        String fromName = offer.fromName == null || offer.fromName.isEmpty() ? "神秘大厨" : offer.fromName;
        TextView tvFromAvatar = findViewById(R.id.tvFromAvatar);
        TextView tvFromTitle = findViewById(R.id.tvFromTitle);
        TextView tvFromSub = findViewById(R.id.tvFromSub);
        tvFromAvatar.setText(LanDeviceAdapter.avatarFor(fromName));
        tvFromTitle.setText("来自「" + fromName + "」的分享");
        tvFromSub.setText("共 " + offer.recipes.size() + " 道菜谱，喜欢的就收下吧");

        LinearLayout container = findViewById(R.id.llIncoming);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < offer.recipes.size(); i++) {
            Recipe r = offer.recipes.get(i);
            View row = inflater.inflate(R.layout.item_incoming_recipe, container, false);
            ((TextView) row.findViewById(R.id.tvInEmoji)).setText(emojiFor(r));
            ((TextView) row.findViewById(R.id.tvInTitle)).setText(r.title);
            ((TextView) row.findViewById(R.id.tvInMeta)).setText(
                    "⏱ " + r.duration + " 分钟 · " + r.ingredients.size() + " 种配料 · " + r.steps.size() + " 步");
            final int idx = i;
            row.setOnClickListener(v -> {
                acceptedFlags[idx] = !acceptedFlags[idx];
                bindRow(row, idx);
                updateConfirm();
            });
            Ui.pressScale(row);
            container.addView(row);
            bindRow(row, idx);
        }

        btnConfirm = findViewById(R.id.btnConfirm);
        MaterialButton btnRejectAll = findViewById(R.id.btnRejectAll);
        MaterialButton btnAcceptAll = findViewById(R.id.btnAcceptAll);
        btnRejectAll.setOnClickListener(v -> finishWith(new ArrayList<>()));
        btnAcceptAll.setOnClickListener(v -> finishWith(allIndices()));
        btnConfirm.setOnClickListener(v -> finishWith(acceptedIndices()));
        updateConfirm();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishWith(new ArrayList<>());
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (!responded && offerId != null) {
            responded = true;
            LanShareManager.get(this).respond(offerId, new ArrayList<>());
        }
        LanShareManager.get(this).releaseOffer(offerId);
    }

    private void bindRow(View row, int idx) {
        TextView state = row.findViewById(R.id.tvInState);
        if (acceptedFlags[idx]) {
            state.setText("收下 ✓");
            state.setTextColor(0xFF065F3C);
            Ui.tintBg(state, 0xFFD9F7E8);
            row.setAlpha(1f);
        } else {
            state.setText("婉拒");
            state.setTextColor(0xFF6B7A73);
            Ui.tintBg(state, 0xFFEDF2EF);
            row.setAlpha(0.62f);
        }
    }

    private void updateConfirm() {
        int count = acceptedIndices().size();
        btnConfirm.setText(count == 0 ? "都不收" : "确认(" + count + ")");
    }

    private List<Integer> allIndices() {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < offer.recipes.size(); i++) list.add(i);
        return list;
    }

    private List<Integer> acceptedIndices() {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < acceptedFlags.length; i++) {
            if (acceptedFlags[i]) list.add(i);
        }
        return list;
    }

    private void finishWith(List<Integer> indices) {
        if (responded) return;
        responded = true;
        int saved = 0;
        if (offer != null) {
            for (int idx : indices) {
                if (idx < 0 || idx >= offer.recipes.size()) continue;
                Recipe r = offer.recipes.get(idx);
                r.id = 0;
                r.createdAt = System.currentTimeMillis();
                RecipeRepo.save(this, r);
                saved++;
            }
        }
        if (offerId != null) LanShareManager.get(this).respond(offerId, indices);
        if (saved > 0) {
            Toast.makeText(this, "已收入 " + saved + " 道菜谱 🎉", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "已婉拒，这次先不收啦", Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private String emojiFor(Recipe r) {
        if (r.ingredients != null && !r.ingredients.isEmpty()) {
            DictItem d = DictRepo.find(this, r.ingredients.get(0).name);
            if (d != null && d.emoji != null && !d.emoji.isEmpty()) return d.emoji;
        }
        return "🍳";
    }
}
