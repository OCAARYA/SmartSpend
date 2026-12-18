package com.example.smartspend;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Monthly category budget management screen backed by Firestore budgets and BudgetHelper.
 */
public class BudgetActivity extends AppCompatActivity {

    private FirebaseUser user;
    private FirebaseFirestore db;
    private View layoutBudgetLoading, layoutBudgetContent;
    private LinearLayout layoutBudgets;
    private TextView tvOverviewRemaining, tvOverviewStatus, tvOverviewSpent, tvOverviewLimit, tvBudgetCount;
    private LinearProgressIndicator progressOverview;
    private final Set<String> activeCategories = new HashSet<>();
    private boolean isLoading = false;
    private boolean hasLoadedOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        BottomNav.setup(this, R.id.navBudget);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        layoutBudgetLoading = findViewById(R.id.layoutBudgetLoading);
        layoutBudgetContent = findViewById(R.id.layoutBudgetContent);
        layoutBudgets = findViewById(R.id.layoutBudgets);
        tvOverviewRemaining = findViewById(R.id.tvOverviewRemaining);
        tvOverviewStatus = findViewById(R.id.tvOverviewStatus);
        tvOverviewSpent = findViewById(R.id.tvOverviewSpent);
        tvOverviewLimit = findViewById(R.id.tvOverviewLimit);
        tvBudgetCount = findViewById(R.id.tvBudgetCount);
        progressOverview = findViewById(R.id.progressOverview);

        String month = new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(new Date());
        ((TextView) findViewById(R.id.tvMonth))
                .setText(getString(R.string.budget_subtitle, month));

        findViewById(R.id.btnAddBudget).setOnClickListener(v -> showBudgetSheet(null, 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (user != null && !isLoading) loadBudgets();
    }

    private void loadBudgets() {
        isLoading = true;
        BudgetHelper.ensureCurrentMonth(db, user.getUid(), this::loadBudgetsNow);
    }

    private void loadBudgetsNow() {
        if (isFinishing() || isDestroyed()) return;
        db.collection("users").document(user.getUid()).collection("budgets")
                .whereEqualTo("period", FinanceUtil.currentPeriod())
                .get()
                .addOnSuccessListener(snap -> loadSpent(snap.getDocuments()))
                .addOnFailureListener(e -> {
                    onLoadFinished();
                    Toast.makeText(this,
                            "Failed to load budgets: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadSpent(List<DocumentSnapshot> budgets) {
        if (isFinishing() || isDestroyed()) return;
        db.collection("users").document(user.getUid()).collection("transactions")
                .whereGreaterThanOrEqualTo("date", FinanceUtil.monthStart())
                .whereLessThan("date", FinanceUtil.nextMonthStart())
                .get()
                .addOnSuccessListener(snap -> {
                    Map<String, Long> spent = new HashMap<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Long amount = d.getLong("amount");
                        String type = d.getString("type");
                        String category = d.getString("category");
                        if (amount == null || category == null || !"expense".equals(type)) continue;
                        spent.put(category, spent.getOrDefault(category, 0L) + amount);
                    }
                    render(budgets, spent);
                })
                .addOnFailureListener(e -> {
                    onLoadFinished();
                    Toast.makeText(this,
                            "Failed to load transactions: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void onLoadFinished() {
        isLoading = false;
        hasLoadedOnce = true;
        if (layoutBudgetLoading != null) layoutBudgetLoading.setVisibility(View.GONE);
        if (layoutBudgetContent != null) layoutBudgetContent.setVisibility(View.VISIBLE);
    }

    private void render(List<DocumentSnapshot> budgets, Map<String, Long> spent) {
        layoutBudgets.removeAllViews();
        activeCategories.clear();

        long totalLimit = 0;
        long totalSpent = 0;
        for (DocumentSnapshot d : budgets) {
            String category = d.getString("category");
            Long limit = d.getLong("limitAmount");
            if (category == null || limit == null) continue;
            activeCategories.add(category);
            totalLimit += limit;
            totalSpent += spent.getOrDefault(category, 0L);
        }

        renderOverview(totalSpent, totalLimit, activeCategories.size());

        if (budgets.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setBackgroundResource(R.drawable.bg_card_surface);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            int pad = Math.round(28 * getResources().getDisplayMetrics().density);
            emptyBox.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
            emptyBox.setLayoutParams(lp);

            TextView title = new TextView(this);
            title.setText(R.string.budget_empty_title);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14);
            title.setGravity(Gravity.CENTER);
            title.setTypeface(ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_bold));

            TextView sub = new TextView(this);
            sub.setText(R.string.budget_empty_sub);
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            sub.setTextSize(12);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, Math.round(6 * getResources().getDisplayMetrics().density), 0, 0);

            emptyBox.addView(title);
            emptyBox.addView(sub);
            layoutBudgets.addView(emptyBox);
            onLoadFinished();
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (DocumentSnapshot d : budgets) {
            String category = d.getString("category");
            Long limit = d.getLong("limitAmount");
            if (category == null || limit == null) continue;

            long used = spent.getOrDefault(category, 0L);
            long remaining = limit - used;
            int percent = FinanceUtil.percent(used, limit);
            boolean isOver = used > limit;

            View card = inflater.inflate(R.layout.item_budget, layoutBudgets, false);
            ImageView icon = card.findViewById(R.id.ivBudgetIcon);
            View iconTile = card.findViewById(R.id.flBudgetIcon);
            TextView name = card.findViewById(R.id.tvBudgetName);
            TextView info = card.findViewById(R.id.tvBudgetInfoItem);
            TextView remainingTv = card.findViewById(R.id.tvBudgetRemaining);
            TextView status = card.findViewById(R.id.tvBudgetStatus);
            LinearProgressIndicator progress = card.findViewById(R.id.progressBudgetItem);

            CategoryStyle.applyTo(icon, iconTile, category);
            name.setText(category);
            info.setText(FinanceUtil.rupiah(used) + " of " + FinanceUtil.rupiah(limit));
            progress.setProgress(Math.min(100, percent));

            int barColor = isOver
                    ? ContextCompat.getColor(this, R.color.brand_coral)
                    : CategoryStyle.accentColor(this, category);
            progress.setIndicatorColor(barColor);

            if (isOver) {
                remainingTv.setText("Over by " + FinanceUtil.rupiah(Math.abs(remaining)));
                remainingTv.setTextColor(ContextCompat.getColor(this, R.color.brand_coral));
            } else {
                remainingTv.setText(FinanceUtil.rupiah(remaining) + " left");
                remainingTv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            }
            status.setText(percent + "%");

            card.setOnClickListener(v -> showBudgetSheet(category, limit));
            card.findViewById(R.id.btnEditBudget).setOnClickListener(v ->
                    showBudgetSheet(category, limit));
            card.findViewById(R.id.btnDeleteBudget).setOnClickListener(v ->
                    confirmDelete(category));

            layoutBudgets.addView(card);
        }
        onLoadFinished();
    }

    private void renderOverview(long totalSpent, long totalLimit, int count) {
        tvBudgetCount.setText(count + " active");
        tvOverviewSpent.setText("Spent: " + FinanceUtil.rupiah(totalSpent));
        tvOverviewLimit.setText("Total Limit: " + FinanceUtil.rupiah(totalLimit));

        long remaining = totalLimit - totalSpent;
        tvOverviewRemaining.setText(FinanceUtil.rupiah(remaining));
        tvOverviewRemaining.setTextColor(ContextCompat.getColor(
                this, remaining < 0 ? R.color.brand_coral : R.color.text_primary));

        if (totalLimit <= 0) {
            progressOverview.setProgress(0);
            progressOverview.setIndicatorColor(ContextCompat.getColor(this, R.color.brand_mint));
            tvOverviewStatus.setText(R.string.budget_status_empty);
            tvOverviewStatus.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            return;
        }

        int pct = FinanceUtil.percent(totalSpent, totalLimit);
        progressOverview.setProgress(Math.min(100, pct));

        if (pct >= 100) {
            tvOverviewStatus.setText(R.string.budget_status_over_limit);
            tvOverviewStatus.setTextColor(ContextCompat.getColor(this, R.color.brand_coral));
            progressOverview.setIndicatorColor(ContextCompat.getColor(this, R.color.brand_coral));
        } else if (pct >= 80) {
            tvOverviewStatus.setText(R.string.budget_status_near_limit);
            tvOverviewStatus.setTextColor(ContextCompat.getColor(this,
                    PrefsHelper.isDarkMode(this) ? R.color.brand_gold : R.color.brand_gold_dark));
            progressOverview.setIndicatorColor(ContextCompat.getColor(this, R.color.brand_gold));
        } else {
            tvOverviewStatus.setText(R.string.budget_status_on_track);
            tvOverviewStatus.setTextColor(ContextCompat.getColor(this, R.color.brand_mint));
            progressOverview.setIndicatorColor(ContextCompat.getColor(this, R.color.brand_mint));
        }
    }

    private void showBudgetSheet(String existingCategory, long existingLimit) {
        boolean editing = existingCategory != null;

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_budget, null);
        dialog.setContentView(view);

        TextView tvTitle = view.findViewById(R.id.tvSheetBudgetTitle);
        Spinner spCategory = view.findViewById(R.id.spDialogCategory);
        EditText etLimit = view.findViewById(R.id.etDialogLimit);
        TextView tvError = view.findViewById(R.id.tvDialogError);

        tvTitle.setText(editing ? R.string.budget_sheet_edit : R.string.budget_sheet_add);
        FinanceUtil.rupiahInput(etLimit);

        if (editing) {
            for (int i = 0; i < spCategory.getCount(); i++) {
                if (spCategory.getItemAtPosition(i).toString().equals(existingCategory)) {
                    spCategory.setSelection(i);
                    break;
                }
            }
            spCategory.setEnabled(false);
            etLimit.setText(String.valueOf(existingLimit));
            etLimit.setSelection(etLimit.getText().length());
        } else {
            for (int i = 0; i < spCategory.getCount(); i++) {
                if (!activeCategories.contains(spCategory.getItemAtPosition(i).toString())) {
                    spCategory.setSelection(i);
                    break;
                }
            }
            etLimit.setText("");
        }

        view.findViewById(R.id.btnCloseBudgetSheet).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnCancelBudget).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnSaveBudget).setOnClickListener(v -> {
            tvError.setVisibility(View.GONE);
            Long parsedLimit = FinanceUtil.parseFormattedAmount(String.valueOf(etLimit.getText()));
            long limit = parsedLimit == null ? 0L : parsedLimit;
            if (limit <= 0) {
                tvError.setText("Limit must be greater than Rp0.");
                tvError.setVisibility(View.VISIBLE);
                return;
            }
            dialog.dismiss();
            saveBudget(spCategory.getSelectedItem().toString(), limit);
        });

        dialog.show();
    }

    private void saveBudget(String category, long limit) {
        String period = FinanceUtil.currentPeriod();
        Map<String, Object> data = new HashMap<>();
        data.put("category", category);
        data.put("limitAmount", limit);
        data.put("period", period);

        db.collection("users").document(user.getUid()).collection("budgets")
                .document(period + "_" + category)
                .set(data)
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "Budget saved", Toast.LENGTH_SHORT).show();
                    loadBudgets();
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to save: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void confirmDelete(String category) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete budget for " + category + "?")
                .setMessage("Your transactions are not deleted, only the budget limit.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        db.collection("users").document(user.getUid()).collection("budgets")
                                .document(FinanceUtil.currentPeriod() + "_" + category)
                                .delete()
                                .addOnSuccessListener(v -> {
                                    Toast.makeText(this, "Budget deleted",
                                            Toast.LENGTH_SHORT).show();
                                    loadBudgets();
                                })
                                .addOnFailureListener(e -> Toast.makeText(this,
                                        "Failed to delete: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show()))
                .show();
    }
}
