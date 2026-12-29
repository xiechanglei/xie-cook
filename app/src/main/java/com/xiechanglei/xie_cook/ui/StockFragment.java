package com.xiechanglei.xie_cook.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.xiechanglei.xie_cook.AddEditStockActivity;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Anim;
import com.xiechanglei.xie_cook.util.DateUtil;
import com.xiechanglei.xie_cook.util.Ui;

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
