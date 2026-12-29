package com.xiechanglei.xie_cook.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputLayout;
import com.xiechanglei.xie_cook.AddEditStockActivity;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.data.DictRepo;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.DictItem;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Ui;
import com.xiechanglei.xie_cook.util.Units;

import java.util.ArrayList;
import java.util.List;

public class StockFragment extends Fragment {
    private final StockAdapter adapter = new StockAdapter();
    private RecyclerView rv;
    private View empty;
    private TextView tvSub, tvEmptyEmoji, tvEmptyTitle, tvEmptySub;
    private ExtendedFloatingActionButton fab;
    private TabLayout tabKind;
    private ChipGroup chipFilter;
    private EditText etSearch;

    private int kind = StockItem.KIND_INGREDIENT;
    private int filter = 0; // 0 全部 1 快过期 2 已过期
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stock, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        Ui.applyTopInset(v.findViewById(R.id.stockHeader));
        tvSub = v.findViewById(R.id.tvStockSub);
        rv = v.findViewById(R.id.rvStock);
        empty = v.findViewById(R.id.stockEmpty);
        tvEmptyEmoji = v.findViewById(R.id.tvStockEmptyEmoji);
        tvEmptyTitle = v.findViewById(R.id.tvStockEmptyTitle);
        tvEmptySub = v.findViewById(R.id.tvStockEmptySub);
        fab = v.findViewById(R.id.fabAddStock);
        tabKind = v.findViewById(R.id.tabKind);
        chipFilter = v.findViewById(R.id.chipFilter);
        etSearch = v.findViewById(R.id.etStockSearch);

        tabKind.addTab(tabKind.newTab().setText("食材 🥬"));
        tabKind.addTab(tabKind.newTab().setText("调味料 🧂"));
        tabKind.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                kind = tab.getPosition() == 0 ? StockItem.KIND_INGREDIENT : StockItem.KIND_SEASONING;
                updateFab();
                load();
                Anim.pop(fab);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        chipFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            filter = id == R.id.chipSoon ? 1 : id == R.id.chipExpired ? 2 : 0;
            load();
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                load();
            }
        });

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        adapter.setListener(new StockAdapter.Listener() {
            @Override
            public void onStockClick(StockItem item) {
                Intent i = new Intent(requireContext(), AddEditStockActivity.class);
                i.putExtra(AddEditStockActivity.EXTRA_ID, item.id);
                i.putExtra(AddEditStockActivity.EXTRA_KIND, item.kind);
                startActivity(i);
            }

            @Override
            public void onStockLongClick(StockItem item) {
                confirmDelete(item);
            }

            @Override
            public void onStockConsume(StockItem item) {
                askConsume(item);
            }
        });

        View.OnClickListener add = view -> {
            Intent i = new Intent(requireContext(), AddEditStockActivity.class);
            i.putExtra(AddEditStockActivity.EXTRA_KIND, kind);
            startActivity(i);
        };
        fab.setOnClickListener(add);
        v.findViewById(R.id.btnStockEmpty).setOnClickListener(add);
        updateFab();
    }

    private void updateFab() {
        fab.setText(kind == StockItem.KIND_INGREDIENT ? "添加食材" : "添加调味料");
    }

    private void confirmDelete(StockItem item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("移除「" + item.name + "」？")
                .setMessage("会从储备中删除这件食材，操作不可撤销。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("移除", (d, w) -> {
                    StockRepo.delete(requireContext(), item.id);
                    load();
                })
                .show();
    }

    /** 用掉当前批次：手动填数量或拖滑块，扣到 0 自动移除该批次 */
    private void askConsume(StockItem item) {
        if (!isAdded()) return;
        View box = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_stock_consume, null);
        TextView emoji = box.findViewById(R.id.tvConsumeEmoji);
        TextView info = box.findViewById(R.id.tvConsumeInfo);
        TextInputLayout til = box.findViewById(R.id.tilConsumeAmount);
        EditText et = box.findViewById(R.id.etConsumeAmount);
        SeekBar sb = box.findViewById(R.id.sbConsume);

        emoji.setText(item.emoji == null || item.emoji.isEmpty() ? "🍽️" : item.emoji);
        info.setText("当前 " + item.amountText() + " · " + DateUtil.shortDate(item.expiryDate()) + " 到期 · "
                + DateUtil.daysLeftText(item.daysLeft()));

        sb.setMax(100);
        sb.setProgress(0);
        final boolean[] syncing = {false};
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || syncing[0]) return;
                syncing[0] = true;
                if (progress <= 0) {
                    et.setText("");
                } else {
                    double q = qtyByPercent(item, progress);
                    et.setText(Units.fmt(q) + item.unit);
                    et.setSelection(et.getText().length());
                }
                syncing[0] = false;
                til.setError(null);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (syncing[0]) return;
                String txt = s.toString().trim();
                double q = txt.isEmpty() ? 0 : resolveConsumeQty(item, txt);
                int p = q <= 0 ? 0 : (int) Math.round(Math.min(1, q / item.amount) * 100);
                syncing[0] = true;
                if (sb.getProgress() != p) sb.setProgress(p);
                syncing[0] = false;
                til.setError(null);
            }
        });

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setFillViewport(false);
        scroll.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dlg = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("用掉「" + item.name + "」")
                .setView(scroll)
                .setNegativeButton("取消", null)
                .setPositiveButton("用掉", null)
                .create();
        dlg.setOnShowListener(d -> {
            Ui.makeDialogImeSafe(dlg, scroll, et);
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String txt = et.getText().toString().trim();
                if (txt.isEmpty()) {
                    til.setError("填一下用掉了多少");
                    Anim.wiggle(et);
                    return;
                }
                double qty = resolveConsumeQty(item, txt);
                if (qty <= 0) {
                    til.setError("没看懂这个数量，试试 2个 / 200g");
                    Anim.wiggle(et);
                    return;
                }
                til.setError(null);
                double left = StockRepo.consume(requireContext(), item.id, qty);
                if (left < 0) return;
                dlg.dismiss();
                if (left <= 0) {
                    Toast.makeText(requireContext(),
                            "「" + item.name + "」这一批已用完，已从储备移除 🧺",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(),
                            "「" + item.name + "」用掉 " + Units.fmt(qty) + item.unit
                                    + "，还剩 " + Units.fmt(left) + item.unit,
                            Toast.LENGTH_SHORT).show();
                }
                load();
            });
        });
        dlg.show();
    }

    /** 滑块百分比换算成实际扣减量：个/颗等计数单位取整，克/斤等称重单位保留一位小数 */
    private double qtyByPercent(StockItem item, int progress) {
        double q = item.amount * progress / 100.0;
        if (isDiscreteUnit(item.unit)) {
            q = Math.round(q);
            if (q < 1) q = 1;
        } else {
            q = Math.round(q * 10) / 10.0;
            if (q < 0.1) q = 0.1;
        }
        if (q > item.amount) q = item.amount;
        return q;
    }

    private boolean isDiscreteUnit(String unit) {
        String u = Units.normUnit(unit);
        switch (u) {
            case "个":
            case "颗":
            case "只":
            case "枚":
            case "根":
            case "片":
            case "条":
            case "棵":
            case "头":
            case "把":
            case "袋":
            case "瓶":
            case "盒":
            case "罐":
            case "包":
            case "块":
            case "支":
            case "张":
            case "份":
            case "朵":
            case "瓣":
                return true;
            default:
                return false;
        }
    }

    /** 把输入数量换算成该批次的计量单位：同单位直接算，不同单位用词典克重换算；超出当前数量按全部用完处理 */
    private double resolveConsumeQty(StockItem item, String text) {
        Units.Parsed p = Units.parse(text);
        if (p.value <= 0) return -1;
        String inUnit = Units.normUnit(p.unit);
        String itemUnit = Units.normUnit(item.unit);
        double qty;
        if (inUnit.isEmpty() || inUnit.equals(itemUnit)) {
            qty = p.value;
        } else {
            DictItem dict = DictRepo.find(requireContext(), item.name);
            double fromG = Units.toGrams(p.value, p.unit, dict);
            double perUnit = Units.toGrams(1, item.unit, dict);
            if (fromG <= 0 || perUnit <= 0) return -1;
            qty = fromG / perUnit;
        }
        if (qty > item.amount) qty = item.amount;
        return qty <= 0 ? -1 : qty;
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
        List<StockItem> all = StockRepo.list(requireContext(), kind);
        int expiring = 0;
        int expired = 0;
        for (StockItem s : all) {
            int d = s.daysLeft();
            if (d <= 5) expiring++;
            if (d < 0) expired++;
        }
        String summary = "共 " + all.size() + " 件";
        if (expiring > 0) summary += " · " + expiring + " 件快过期";
        if (expired > 0) summary += " · " + expired + " 件已过期";
        if (all.isEmpty()) summary = kind == StockItem.KIND_INGREDIENT ? "记录食材的购买时间与储藏方式" : "调味料单独管理，一目了然";
        tvSub.setText(summary);

        List<StockItem> filtered = new ArrayList<>();
        for (StockItem s : all) {
            int d = s.daysLeft();
            if (filter == 1 && d > 5) continue;
            if (filter == 2 && d >= 0) continue;
            if (!query.isEmpty()) {
                String q = query.toLowerCase();
                boolean hit = s.name.toLowerCase().contains(q) || (s.category != null && s.category.toLowerCase().contains(q));
                if (!hit) continue;
            }
            filtered.add(s);
        }
        adapter.setData(filtered);

        boolean showEmpty = filtered.isEmpty();
        empty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        rv.setVisibility(showEmpty ? View.GONE : View.VISIBLE);
        if (showEmpty) {
            if (!all.isEmpty()) {
                tvEmptyEmoji.setText("🔍");
                tvEmptyTitle.setText("没有找到相关项");
                tvEmptySub.setText("换个关键词或筛选条件试试");
                empty.findViewById(R.id.btnStockEmpty).setVisibility(View.GONE);
            } else {
                empty.findViewById(R.id.btnStockEmpty).setVisibility(View.VISIBLE);
                if (kind == StockItem.KIND_INGREDIENT) {
                    tvEmptyEmoji.setText("🧺");
                    tvEmptyTitle.setText("储备还是空的");
                    tvEmptySub.setText("记下家里的食材，按购买时间和储藏方式提醒你临期");
                    ((com.google.android.material.button.MaterialButton) empty.findViewById(R.id.btnStockEmpty)).setText("添加第一件食材");
                } else {
                    tvEmptyEmoji.setText("🧂");
                    tvEmptyTitle.setText("还没有调味料");
                    tvEmptySub.setText("把厨房里的油盐酱醋记下来，做菜时自动匹配");
                    ((com.google.android.material.button.MaterialButton) empty.findViewById(R.id.btnStockEmpty)).setText("添加第一瓶调味料");
                }
            }
        }
    }
}
