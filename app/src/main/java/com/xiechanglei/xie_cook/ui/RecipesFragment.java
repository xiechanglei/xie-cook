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
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.xiechanglei.xie_cook.AddEditRecipeActivity;
import com.xiechanglei.xie_cook.LanShareActivity;
import com.xiechanglei.xie_cook.R;
import com.xiechanglei.xie_cook.RecipeDetailActivity;
import com.xiechanglei.xie_cook.data.RecipeRepo;
import com.xiechanglei.xie_cook.data.Recommender;
import com.xiechanglei.xie_cook.data.StockRepo;
import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.model.StockItem;
import com.xiechanglei.xie_cook.util.Ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RecipesFragment extends Fragment {
    private final RecipeAdapter adapter = new RecipeAdapter();
    private RecyclerView rv;
    private View empty;
    private TextView tvSub, tvEmptyTitle, tvEmptySub;
    private EditText etSearch;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_recipes, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        Ui.applyTopInset(v.findViewById(R.id.recipesHeader));
        rv = v.findViewById(R.id.rvRecipes);
        empty = v.findViewById(R.id.recipesEmpty);
        tvSub = v.findViewById(R.id.tvRecipesSub);
        tvEmptyTitle = v.findViewById(R.id.tvRecipesEmptyTitle);
        tvEmptySub = v.findViewById(R.id.tvRecipesEmptySub);
        etSearch = v.findViewById(R.id.etRecipeSearch);
        ExtendedFloatingActionButton fab = v.findViewById(R.id.fabAddRecipe);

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
        adapter.setListener(new RecipeAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe r) {
                Intent i = new Intent(requireContext(), RecipeDetailActivity.class);
                i.putExtra(RecipeDetailActivity.EXTRA_ID, r.id);
                startActivity(i);
            }

            @Override
            public void onRecipeLongClick(Recipe r) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("删除「" + r.title + "」？")
                        .setMessage("删除后无法恢复。")
                        .setNegativeButton("再想想", null)
                        .setPositiveButton("删除", (d, w) -> {
                            RecipeRepo.delete(requireContext(), r.id);
                            load();
                            if (getActivity() instanceof com.xiechanglei.xie_cook.MainActivity)
                                ((com.xiechanglei.xie_cook.MainActivity) getActivity()).refreshBadge();
                        })
                        .show();
            }
        });

        View.OnClickListener add = view -> startActivity(new Intent(requireContext(), AddEditRecipeActivity.class));
        fab.setOnClickListener(add);
        v.findViewById(R.id.btnRecipesEmpty).setOnClickListener(add);

        View btnShare = v.findViewById(R.id.btnShareRecipes);
        btnShare.setOnClickListener(view -> {
            if (RecipeRepo.count(requireContext()) == 0) {
                Toast.makeText(requireContext(), "还没有菜谱，先写一道拿手菜吧 🍳", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(requireContext(), LanShareActivity.class));
        });
        Ui.pressScale(btnShare);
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
        List<Recipe> recipes = RecipeRepo.list(requireContext(), query);
        List<StockItem> stock = StockRepo.listAll(requireContext());
        Map<Long, Recommender.Match> matches = new HashMap<>();
        int canCook = 0;
        for (Recipe r : recipes) {
            Recommender.Match m = Recommender.analyze(requireContext(), r, stock);
            matches.put(r.id, m);
            if (m.canCook()) canCook++;
        }
        adapter.setData(recipes, matches);
        boolean isEmpty = recipes.isEmpty();
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rv.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        if (isEmpty) {
            if (!query.isEmpty()) {
                tvEmptyTitle.setText("没有找到相关菜谱");
                tvEmptySub.setText("换个菜名或食材关键词试试");
                empty.findViewById(R.id.btnRecipesEmpty).setVisibility(View.GONE);
            } else {
                tvEmptyTitle.setText("还没有记录菜谱");
                tvEmptySub.setText("把拿手菜的备菜、烹饪过程和心得记下来");
                empty.findViewById(R.id.btnRecipesEmpty).setVisibility(View.VISIBLE);
            }
        }
        tvSub.setText(recipes.isEmpty() ? "记录备菜、步骤与营养，随时开做"
                : "共 " + recipes.size() + " 道菜谱 · " + canCook + " 道现在就能做");
    }
}
