package com.example.smartspend;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Searchable, filterable, date-grouped transaction history with detail/edit/delete sheet.
 */
public class HistoryActivity extends AppCompatActivity {

    private static final String FILTER_ALL = "all";
    private static final String FILTER_EXPENSE = "expense";
    private static final String FILTER_INCOME = "income";

    private final SimpleDateFormat fullDateFormat =
            new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);

    private FirebaseUser user;
    private FirebaseFirestore db;

    private TextView tvHistoryCount;
    private TextView chipTypeAll, chipTypeExpense, chipTypeIncome;
    private EditText etSearch;
    private Spinner spCategoryFilter, spDateFilter;
    private LinearLayout layoutHistory;

    private List<DocumentSnapshot> allDocs = new ArrayList<>();
    private String typeFilter = FILTER_ALL;
    private String categoryFilter = "All Categories";
    private int dateFilterIndex = 0; // 0=All, 1=Today, 2=Last 7 Days, 3=This Month
    private String searchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        tvHistoryCount = findViewById(R.id.tvHistoryCount);
        chipTypeAll = findViewById(R.id.chipTypeAll);
        chipTypeExpense = findViewById(R.id.chipTypeExpense);
        chipTypeIncome = findViewById(R.id.chipTypeIncome);
        etSearch = findViewById(R.id.etSearch);
        spCategoryFilter = findViewById(R.id.spCategoryFilter);
        spDateFilter = findViewById(R.id.spDateFilter);
        layoutHistory = findViewById(R.id.layoutHistory);

        findViewById(R.id.btnBackHistory).setOnClickListener(v -> finish());

        chipTypeAll.setOnClickListener(v -> setTypeFilter(FILTER_ALL));
        chipTypeExpense.setOnClickListener(v -> setTypeFilter(FILTER_EXPENSE));
        chipTypeIncome.setOnClickListener(v -> setTypeFilter(FILTER_INCOME));

        setupSpinners();
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s.toString().trim().toLowerCase(Locale.US);
                applyFiltersAndRender();
            }
        });

        updateTypeChips();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (user != null) loadHistory();
    }

    private void setupSpinners() {
        List<String> categories = new ArrayList<>();
        categories.add("All Categories");
        for (String c : getResources().getStringArray(R.array.categories)) {
            if (!categories.contains(c)) categories.add(c);
        }
        for (String c : getResources().getStringArray(R.array.income_categories)) {
            if (!categories.contains(c)) categories.add(c);
        }

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, categories);
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategoryFilter.setAdapter(catAdapter);
        spCategoryFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                categoryFilter = categories.get(pos);
                applyFiltersAndRender();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        String[] dateOptions = {"All Dates", "Today", "Last 7 Days", "This Month"};
        ArrayAdapter<String> dateAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, dateOptions);
        dateAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spDateFilter.setAdapter(dateAdapter);
        spDateFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                dateFilterIndex = pos;
                applyFiltersAndRender();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void setTypeFilter(String filter) {
        typeFilter = filter;
        updateTypeChips();
        applyFiltersAndRender();
    }

    private void updateTypeChips() {
        styleChip(chipTypeAll, FILTER_ALL.equals(typeFilter));
        styleChip(chipTypeExpense, FILTER_EXPENSE.equals(typeFilter));
        styleChip(chipTypeIncome, FILTER_INCOME.equals(typeFilter));
    }

    private void styleChip(TextView chip, boolean active) {
        if (active) {
            chip.setBackgroundResource(R.drawable.bg_chip_preset);
            chip.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_mint)));
            chip.setTextColor(ContextCompat.getColor(this, R.color.text_on_mint));
        } else {
            chip.setBackgroundResource(R.drawable.bg_input_box);
            chip.setBackgroundTintList(null);
            chip.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void loadHistory() {
        db.collection("users").document(user.getUid())
                .collection("transactions")
                .orderBy("date", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snap -> {
                    allDocs = snap.getDocuments();
                    applyFiltersAndRender();
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to load transaction history: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
    }

    private void applyFiltersAndRender() {
        Date todayStart = FinanceUtil.todayStart();
        Date last7Start = FinanceUtil.daysFromToday(-6);
        Date monthStart = FinanceUtil.monthStart();
        Date nextMonthStart = FinanceUtil.nextMonthStart();

        List<DocumentSnapshot> filtered = new ArrayList<>();
        for (DocumentSnapshot doc : allDocs) {
            Long amount = doc.getLong("amount");
            String type = doc.getString("type");
            String category = doc.getString("category");
            String note = doc.getString("note");
            Date date = doc.getDate("date");
            if (amount == null || type == null) continue;

            if (!FILTER_ALL.equals(typeFilter) && !typeFilter.equals(type)) continue;
            if (!"All Categories".equals(categoryFilter) && !categoryFilter.equals(category)) {
                continue;
            }

            if (dateFilterIndex == 1) {
                Calendar target = Calendar.getInstance();
                if (date == null) continue;
                target.setTime(date);
                if (!FinanceUtil.isSameDay(target, Calendar.getInstance())) continue;
            } else if (dateFilterIndex == 2) {
                if (date == null || date.before(last7Start)) continue;
            } else if (dateFilterIndex == 3) {
                if (date == null || date.before(monthStart) || !date.before(nextMonthStart)) {
                    continue;
                }
            }

            if (!searchQuery.isEmpty()) {
                String n = note == null ? "" : note.toLowerCase(Locale.US);
                String c = category == null ? "" : category.toLowerCase(Locale.US);
                if (!n.contains(searchQuery) && !c.contains(searchQuery)) continue;
            }

            filtered.add(doc);
        }

        int count = filtered.size();
        tvHistoryCount.setText(count == 1
                ? getString(R.string.history_count_one)
                : getString(R.string.history_count_many, count));

        renderGrouped(filtered);
    }

    private void renderGrouped(List<DocumentSnapshot> docs) {
        layoutHistory.removeAllViews();

        if (docs.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setBackgroundResource(R.drawable.bg_card_surface);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            int pad = Math.round(28 * getResources().getDisplayMetrics().density);
            emptyBox.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText(R.string.history_empty_title);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14);
            title.setGravity(Gravity.CENTER);
            title.setTypeface(ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_bold));

            TextView sub = new TextView(this);
            sub.setText(R.string.history_empty_sub);
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            sub.setTextSize(12);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, Math.round(6 * getResources().getDisplayMetrics().density), 0, 0);

            emptyBox.addView(title);
            emptyBox.addView(sub);
            layoutHistory.addView(emptyBox);
            return;
        }

        Map<String, List<DocumentSnapshot>> groups = new LinkedHashMap<>();
        for (DocumentSnapshot doc : docs) {
            Date date = doc.getDate("date");
            String key = groupLabel(date);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(doc);
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        float density = getResources().getDisplayMetrics().density;
        int dividerColor = ContextCompat.getColor(this, R.color.divider_subtle);
        int dividerHeight = Math.max(1, Math.round(density));
        int sectionIndex = 0;

        for (Map.Entry<String, List<DocumentSnapshot>> entry : groups.entrySet()) {
            TextView header = new TextView(this);
            header.setText(entry.getKey());
            header.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            header.setTextSize(12);
            header.setTypeface(ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_bold));
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            hLp.topMargin = sectionIndex == 0 ? 0 : Math.round(14 * density);
            hLp.bottomMargin = Math.round(6 * density);
            hLp.setMarginStart(Math.round(4 * density));
            header.setLayoutParams(hLp);
            layoutHistory.addView(header);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card_surface);

            List<DocumentSnapshot> items = entry.getValue();
            for (int i = 0; i < items.size(); i++) {
                DocumentSnapshot doc = items.get(i);
                Long amount = doc.getLong("amount");
                String type = doc.getString("type");
                String category = doc.getString("category");
                String note = doc.getString("note");
                Date date = doc.getDate("date");
                if (amount == null || type == null) continue;

                if (i > 0) {
                    View divider = new View(this);
                    divider.setLayoutParams(new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dividerHeight));
                    divider.setBackgroundColor(dividerColor);
                    card.addView(divider);
                }

                View row = inflater.inflate(R.layout.item_transaction, card, false);
                ImageView icon = row.findViewById(R.id.ivItemIcon);
                View tile = row.findViewById(R.id.flItemIcon);
                TextView title = row.findViewById(R.id.tvItemTitle);
                TextView sub = row.findViewById(R.id.tvItemSub);
                TextView amountView = row.findViewById(R.id.tvItemAmount);

                boolean isIncome = "income".equals(type);
                CategoryStyle.applyTo(icon, tile, category);

                String displayCat = category != null ? category : "Other";
                title.setText(note != null && !note.isEmpty() ? note : displayCat);
                String dateLabel = FinanceUtil.friendlyDateLabel(date);
                sub.setText(dateLabel.isEmpty() ? displayCat : displayCat + " · " + dateLabel);

                amountView.setText((isIncome ? "+" : "-") + FinanceUtil.rupiah(amount));
                amountView.setTextColor(ContextCompat.getColor(
                        this, isIncome ? R.color.brand_mint : R.color.brand_coral));

                row.setOnClickListener(v -> showDetailSheet(doc));
                card.addView(row);
            }

            layoutHistory.addView(card);
            sectionIndex++;
        }
    }

    private String groupLabel(Date date) {
        if (date == null) return "Other";
        String friendly = FinanceUtil.friendlyDateLabel(date);
        if ("Today".equals(friendly) || "Yesterday".equals(friendly)) return friendly;
        return fullDateFormat.format(date);
    }

    private void showDetailSheet(DocumentSnapshot doc) {
        Long amount = doc.getLong("amount");
        String type = doc.getString("type");
        String category = doc.getString("category");
        String note = doc.getString("note");
        Date date = doc.getDate("date");
        Long priority = doc.getLong("priority");
        if (amount == null || type == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_transaction_detail, null);
        dialog.setContentView(view);

        boolean isIncome = "income".equals(type);
        String displayCat = category != null ? category : "Other";

        ImageView icon = view.findViewById(R.id.ivDetailIcon);
        View tile = view.findViewById(R.id.flDetailIcon);
        CategoryStyle.applyTo(icon, tile, category);

        TextView tvTitle = view.findViewById(R.id.tvDetailTitle);
        TextView tvCatType = view.findViewById(R.id.tvDetailCategoryType);
        TextView tvAmount = view.findViewById(R.id.tvDetailAmount);
        TextView tvDate = view.findViewById(R.id.tvDetailDate);
        TextView tvNote = view.findViewById(R.id.tvDetailNote);
        View rowPriority = view.findViewById(R.id.rowDetailPriority);
        TextView tvPriority = view.findViewById(R.id.tvDetailPriority);

        tvTitle.setText(note != null && !note.isEmpty() ? note : displayCat);
        tvCatType.setText(displayCat + " · " + (isIncome ? "Income" : "Expense"));
        tvAmount.setText((isIncome ? "+" : "-") + FinanceUtil.rupiah(amount));
        tvAmount.setTextColor(ContextCompat.getColor(
                this, isIncome ? R.color.brand_mint : R.color.brand_coral));

        tvDate.setText(date != null ? fullDateFormat.format(date) : "-");
        tvNote.setText(note != null && !note.isEmpty()
                ? note
                : getString(R.string.history_detail_no_note));

        if (!isIncome && priority != null) {
            rowPriority.setVisibility(View.VISIBLE);
            tvPriority.setText(priority + " of 5");
        } else {
            rowPriority.setVisibility(View.GONE);
        }

        String docId = doc.getId();
        view.findViewById(R.id.btnCloseDetail).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnDetailEdit).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, TransactionActivity.class)
                    .putExtra(TransactionActivity.EXTRA_ID, docId));
        });
        view.findViewById(R.id.btnDetailDelete).setOnClickListener(v ->
                confirmDelete(docId, dialog));

        dialog.show();
    }

    private void confirmDelete(String docId, BottomSheetDialog detailDialog) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete transaction?")
                .setMessage("This transaction will be permanently deleted.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("users").document(user.getUid())
                                .collection("transactions").document(docId)
                                .delete()
                                .addOnSuccessListener(unused -> {
                                    if (detailDialog.isShowing()) detailDialog.dismiss();
                                    Toast.makeText(this, "Transaction deleted",
                                            Toast.LENGTH_SHORT).show();
                                    loadHistory();
                                })
                                .addOnFailureListener(e -> Toast.makeText(this,
                                        "Failed to delete: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show()))
                .show();
    }
}
