package com.xiechanglei.xie_cook.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.MainActivity;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.ShoppingGenerateActivity;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.ShoppingRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.ShoppingItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.List;

public class ShoppingFragment extends Fragment {
    private final ShoppingAdapter adapter = new ShoppingAdapter();
    private RecyclerView rv;
    private View empty;
    private TextView tvSub, tvEmptyTitle, tvEmptySub;
    private EditText etQuickName, etQuickAmount;
    private MaterialButton btnMoveToStock, btnClearChecked;
    private MaterialCardView cardSmartGen;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_shopping, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        Ui.applyTopInset(v.findViewById(R.id.shoppingHeader));
        tvSub = v.findViewById(R.id.tvShoppingSub);
        rv = v.findViewById(R.id.rvShopping);
        empty = v.findViewById(R.id.shoppingEmpty);
        tvEmptyTitle = v.findViewById(R.id.tvShoppingEmptyTitle);
        tvEmptySub = v.findViewById(R.id.tvShoppingEmptySub);
        etQuickName = v.findViewById(R.id.etQuickName);
        etQuickAmount = v.findViewById(R.id.etQuickAmount);
        btnMoveToStock = v.findViewById(R.id.btnMoveToStock);
        btnClearChecked = v.findViewById(R.id.btnClearChecked);
        cardSmartGen = v.findViewById(R.id.cardSmartGen);

        v.findViewById(R.id.btnQuickAdd).setOnClickListener(view -> quickAdd());
        etQuickName.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                quickAdd();
                return true;
            }
            return false;
        });
        etQuickAmount.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                quickAdd();
                return true;
            }
            return false;
        });

        cardSmartGen.setOnClickListener(view -> startActivity(new Intent(requireContext(), ShoppingGenerateActivity.class)));
        Ui.pressScale(cardSmartGen);

        btnMoveToStock.setOnClickListener(view -> moveToStock());
        btnClearChecked.setOnClickListener(view -> clearChecked());

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        adapter.setListener(new ShoppingAdapter.Listener() {
            @Override
            public void onToggle(ShoppingItem item) {
                ShoppingRepo.setChecked(requireContext(), item.id, !item.checked);
                load();
                refreshBadge();
            }

            @Override
            public void onDelete(ShoppingItem item) {
                ShoppingRepo.delete(requireContext(), item.id);
                load();
                refreshBadge();
            }

            @Override
            public void onStockIn(ShoppingItem item) {
                askStockIn(item);
            }
        });
    }

    private void quickAdd() {
        if (!isAdded()) return;
        String name = etQuickName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(requireContext(), "先输入想买的东西", Toast.LENGTH_SHORT).show();
            return;
        }
        ShoppingItem it = new ShoppingItem();
        DictItem d = findExact(name);
        if (d != null) {
            it.name = d.name;
            it.emoji = d.emoji == null || d.emoji.isEmpty() ? "🛒" : d.emoji;
            it.category = d.category == null ? "其他" : d.category;
        } else {
            it.name = DictRepo.canonical(name);
            it.emoji = "🛒";
            it.category = "其他";
        }
        String amount = etQuickAmount.getText().toString().trim();
        if (amount.isEmpty()) amount = "1";
        it.amount = amount;
        it.source = "手动添加";
        ShoppingRepo.addOrMerge(requireContext(), it);
        etQuickName.setText("");
        etQuickAmount.setText("");
        load();
        refreshBadge();
    }

    private DictItem findExact(String name) {
        String n = DictRepo.canonical(name);
        for (DictItem d : DictRepo.all(requireContext())) {
            if (d.name.equals(n) || d.name.equals(name)) return d;
        }
        return null;
    }

    /** 单项直接入库：确认实际买到多少后，从采购清单移除并自动存入储备 */
    private void askStockIn(ShoppingItem item) {
        if (!isAdded()) return;
        View box = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_stock_in, null);
        TextView emoji = box.findViewById(R.id.tvStockInEmoji);
        TextView name = box.findViewById(R.id.tvStockInName);
        EditText amount = box.findViewById(R.id.etBuyAmount);
        emoji.setText(item.emoji == null || item.emoji.isEmpty() ? "🛒" : item.emoji);
        name.setText(item.name);
        String init = item.amount == null ? "" : item.amount.trim();
        amount.setText(init.isEmpty() ? "1" : init);
        amount.setSelection(amount.getText().length());

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setFillViewport(false);
        scroll.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dlg = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("「" + item.name + "」已买到？")
                .setView(scroll)
                .setNegativeButton("取消", null)
                .setPositiveButton("入库", null)
                .create();
        dlg.setOnShowListener(d -> {
            Ui.makeDialogImeSafe(dlg, scroll, amount);
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String amt = amount.getText().toString().trim();
                if (amt.isEmpty()) {
                    Toast.makeText(requireContext(), "填一下实际买了多少吧", Toast.LENGTH_SHORT).show();
                    Anim.wiggle(amount);
                    return;
                }
                item.amount = amt;
                StockItem st = ShoppingRepo.moveToStock(requireContext(), item);
                dlg.dismiss();
                if (st == null) return;
                Toast.makeText(requireContext(),
                        "「" + st.name + "」已从清单划掉并入库：" + st.amountText() + " 🧺",
                        Toast.LENGTH_SHORT).show();
                load();
                refreshBadge();
            });
        });
        dlg.show();
    }

    private void moveToStock() {
        if (!isAdded()) return;
        int checked = ShoppingRepo.checkedCount(requireContext());
        if (checked == 0) {
            Toast.makeText(requireContext(), "先勾选已经买到的物品", Toast.LENGTH_SHORT).show();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("把已购的 " + checked + " 项收入储备？")
                .setMessage("会自动按食材词典带上储藏方式、保质期和营养信息，并提醒你临期时间。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("收入储备", (d, w) -> {
                    int moved = ShoppingRepo.moveCheckedToStock(requireContext());
                    Toast.makeText(requireContext(), "已把 " + moved + " 项收入储备 🧺", Toast.LENGTH_SHORT).show();
                    load();
                    refreshBadge();
                })
                .show();
    }

    private void clearChecked() {
        if (!isAdded()) return;
        int checked = ShoppingRepo.checkedCount(requireContext());
        if (checked == 0) {
            Toast.makeText(requireContext(), "还没有已购项", Toast.LENGTH_SHORT).show();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("清空 " + checked + " 项已购？")
                .setMessage("不会进入储备，直接删除这些已购项。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    ShoppingRepo.deleteChecked(requireContext());
                    load();
                    refreshBadge();
                })
                .show();
    }

    private void refreshBadge() {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshBadge();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) load();
    }

    private void load() {
        if (!isAdded()) return;
        List<ShoppingItem> items = ShoppingRepo.list(requireContext());
        int pending = 0, checked = 0;
        for (ShoppingItem s : items) {
            if (s.checked) checked++;
            else pending++;
        }
        adapter.setData(items);

        if (items.isEmpty()) {
            tvSub.setText("手动添加，或从菜谱智能算缺料");
        } else if (checked > 0) {
            tvSub.setText("待买 " + pending + " 项 · 已购 " + checked + " 项，勾选后可一键入库");
        } else {
            tvSub.setText("待买 " + pending + " 项 · 买完勾选后自动入库储备");
        }
        boolean isEmpty = items.isEmpty();
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rv.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        if (isEmpty) {
            tvEmptyTitle.setText("清单还是空的");
            tvEmptySub.setText("手动添加要买的东西，\n或者从菜谱一键按储备算出缺料");
        }
        btnMoveToStock.setEnabled(checked > 0);
        btnMoveToStock.setAlpha(checked > 0 ? 1f : 0.55f);
        btnClearChecked.setEnabled(checked > 0);
        btnClearChecked.setAlpha(checked > 0 ? 1f : 0.55f);
    }
}
