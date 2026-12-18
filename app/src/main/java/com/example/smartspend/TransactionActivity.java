package com.example.smartspend;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Add or edit an income/expense transaction while preserving the Firestore schema.
 */
public class TransactionActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "transaction_id";

    private final Calendar selectedDate = Calendar.getInstance();
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);

    private FirebaseUser user;
    private FirebaseFirestore db;
    private String editId;
    private boolean essentialFlag;

    private boolean isIncomeMode = false;
    private String selectedCategory = "Food";

    private ScrollView scrollTxForm;
    private View layoutSavedConfirmation;
    private TextView tvSavedSummary;

    private TextView tvTitle, tvTxSubtitle, tvAmountError, tvPriority;
    private TextView btnTypeExpense, btnTypeIncome;
    private EditText etAmount, etDate, etNote;
    private LinearLayout layoutCategoryGrid, layoutExpenseOnly;
    private SeekBar sbPriority;
    private CheckBox cbEssential;
    private MaterialButton btnSave, btnDelete;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction);

        editId = getIntent().getStringExtra(EXTRA_ID);
        BottomNav.setup(this, editId == null ? R.id.navAdd : 0);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        scrollTxForm = findViewById(R.id.scrollTxForm);
        layoutSavedConfirmation = findViewById(R.id.layoutSavedConfirmation);
        tvSavedSummary = findViewById(R.id.tvSavedSummary);

        tvTitle = findViewById(R.id.tvTitle);
        tvTxSubtitle = findViewById(R.id.tvTxSubtitle);
        tvAmountError = findViewById(R.id.tvAmountError);
        tvPriority = findViewById(R.id.tvPriority);
        btnTypeExpense = findViewById(R.id.btnTypeExpense);
        btnTypeIncome = findViewById(R.id.btnTypeIncome);
        etAmount = findViewById(R.id.etAmount);
        etDate = findViewById(R.id.etDate);
        etNote = findViewById(R.id.etNote);
        layoutCategoryGrid = findViewById(R.id.layoutCategoryGrid);
        layoutExpenseOnly = findViewById(R.id.layoutExpenseOnly);
        sbPriority = findViewById(R.id.sbPriority);
        cbEssential = findViewById(R.id.cbEssential);
        btnSave = findViewById(R.id.btnSave);
        btnDelete = findViewById(R.id.btnDelete);

        FinanceUtil.rupiahInput(etAmount);

        etDate.setText(dateFormat.format(selectedDate.getTime()));
        etDate.setOnClickListener(v -> showDatePicker());
        findViewById(R.id.boxDate).setOnClickListener(v -> showDatePicker());

        btnTypeExpense.setOnClickListener(v -> switchType(false, null));
        btnTypeIncome.setOnClickListener(v -> switchType(true, null));

        findViewById(R.id.chip15k).setOnClickListener(v -> applyPreset(15000));
        findViewById(R.id.chip25k).setOnClickListener(v -> applyPreset(25000));
        findViewById(R.id.chip50k).setOnClickListener(v -> applyPreset(50000));
        findViewById(R.id.chip100k).setOnClickListener(v -> applyPreset(100000));

        sbPriority.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updatePriorityText(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        btnSave.setOnClickListener(v -> saveTransaction());
        btnDelete.setOnClickListener(v -> confirmDelete());

        findViewById(R.id.btnAddAnother).setOnClickListener(v -> {
            clearForm();
            layoutSavedConfirmation.setVisibility(View.GONE);
            scrollTxForm.setVisibility(View.VISIBLE);
            scrollTxForm.post(() -> scrollTxForm.scrollTo(0, 0));
        });
        findViewById(R.id.btnBackHome).setOnClickListener(v -> {
            Intent intent = new Intent(this, DashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        if (editId == null) {
            switchType(false, null);
            updatePriorityText(sbPriority.getProgress());
        } else {
            findViewById(R.id.btnBackTx).setVisibility(View.VISIBLE);
            findViewById(R.id.btnBackTx).setOnClickListener(v -> finish());
            findViewById(R.id.includeBottomNav).setVisibility(View.GONE);
            tvTitle.setText(R.string.tx_edit_title);
            tvTxSubtitle.setText(R.string.tx_edit_subtitle);
            btnSave.setText(R.string.tx_save_changes);
            btnDelete.setVisibility(View.VISIBLE);
            cbEssential.setVisibility(View.GONE);
            updatePriorityText(sbPriority.getProgress());
            loadTransaction();
        }
    }

    private CollectionReference transactions() {
        return db.collection("users").document(user.getUid()).collection("transactions");
    }

    private void applyPreset(long amount) {
        etAmount.setText(String.valueOf(amount));
        etAmount.setSelection(etAmount.getText().length());
        tvAmountError.setVisibility(View.GONE);
    }

    private void updatePriorityText(int progress) {
        tvPriority.setText("Priority " + (progress + 1) + "/5");
    }

    private void switchType(boolean income, String selectCategory) {
        isIncomeMode = income;

        if (income) {
            btnTypeIncome.setBackgroundResource(R.drawable.bg_card_surface);
            btnTypeIncome.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_mint)));
            btnTypeIncome.setTextColor(ContextCompat.getColor(this, R.color.text_on_mint));

            btnTypeExpense.setBackground(null);
            btnTypeExpense.setBackgroundTintList(null);
            btnTypeExpense.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else {
            btnTypeExpense.setBackgroundResource(R.drawable.bg_card_surface);
            btnTypeExpense.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_coral)));
            btnTypeExpense.setTextColor(ContextCompat.getColor(this, R.color.text_on_coral));

            btnTypeIncome.setBackground(null);
            btnTypeIncome.setBackgroundTintList(null);
            btnTypeIncome.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }

        etNote.setHint(income ? R.string.tx_note_hint_income : R.string.tx_note_hint_expense);
        layoutExpenseOnly.setVisibility(income ? View.GONE : View.VISIBLE);

        String[] items = getResources().getStringArray(
                income ? R.array.income_categories : R.array.categories);

        if (selectCategory != null) {
            selectedCategory = selectCategory;
        } else if (!contains(items, selectedCategory)) {
            selectedCategory = items[0];
        }

        renderCategoryGrid(items);
    }

    private boolean contains(String[] items, String value) {
        for (String item : items) {
            if (item.equals(value)) return true;
        }
        return false;
    }

    private void renderCategoryGrid(String[] categories) {
        layoutCategoryGrid.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        float density = getResources().getDisplayMetrics().density;
        int gap = Math.round(8 * density);

        for (int i = 0; i < categories.length; i += 3) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = gap;
            row.setLayoutParams(rowLp);

            for (int col = 0; col < 3; col++) {
                int idx = i + col;
                if (idx < categories.length) {
                    String cat = categories[idx];
                    View card = inflater.inflate(R.layout.item_category_card, row, false);
                    LinearLayout.LayoutParams cardLp = (LinearLayout.LayoutParams) card.getLayoutParams();
                    if (col < 2) cardLp.setMarginEnd(gap);
                    card.setLayoutParams(cardLp);

                    boolean selected = cat.equals(selectedCategory);
                    card.setBackgroundResource(selected
                            ? R.drawable.bg_category_card_selected
                            : R.drawable.bg_category_card);

                    ImageView icon = card.findViewById(R.id.ivCatIcon);
                    View tile = card.findViewById(R.id.flCatIcon);
                    TextView label = card.findViewById(R.id.tvCatLabel);
                    CategoryStyle.applyTo(icon, tile, cat);
                    label.setText(cat);

                    card.setOnClickListener(v -> {
                        selectedCategory = cat;
                        renderCategoryGrid(categories);
                    });
                    row.addView(card);
                } else {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spacerLp = new LinearLayout.LayoutParams(
                            0, 0, 1f);
                    if (col < 2) spacerLp.setMarginEnd(gap);
                    spacer.setLayoutParams(spacerLp);
                    spacer.setBackgroundColor(Color.TRANSPARENT);
                    row.addView(spacer);
                }
            }
            layoutCategoryGrid.addView(row);
        }
    }

    private void loadTransaction() {
        transactions().document(editId).get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                finish();
                return;
            }

            boolean income = "income".equals(doc.getString("type"));
            switchType(income, doc.getString("category"));

            Long amount = doc.getLong("amount");
            if (amount != null) etAmount.setText(String.valueOf(amount));
            etNote.setText(doc.getString("note"));

            Date date = doc.getDate("date");
            if (date != null) {
                selectedDate.setTime(date);
                etDate.setText(dateFormat.format(date));
            }

            Long priority = doc.getLong("priority");
            if (priority != null) sbPriority.setProgress((int) (priority - 1));
            updatePriorityText(sbPriority.getProgress());

            essentialFlag = Boolean.TRUE.equals(doc.getBoolean("essential"));
        }).addOnFailureListener(this::onFailed);
    }

    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {
                    selectedDate.set(year, month, day);
                    etDate.setText(dateFormat.format(selectedDate.getTime()));
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void saveTransaction() {
        tvAmountError.setVisibility(View.GONE);

        Long parsedObj = FinanceUtil.parseFormattedAmount(String.valueOf(etAmount.getText()));
        if (parsedObj == null) {
            tvAmountError.setText("Enter the amount as a number");
            tvAmountError.setVisibility(View.VISIBLE);
            return;
        }
        long parsed = parsedObj;
        if (parsed <= 0) {
            tvAmountError.setText("Amount must be greater than Rp0");
            tvAmountError.setVisibility(View.VISIBLE);
            return;
        }

        final long amount = parsed;
        final boolean income = isIncomeMode;
        final String category = selectedCategory;
        final Date savedDate = selectedDate.getTime();
        final String noteText = String.valueOf(etNote.getText()).trim();
        final boolean essential = !income && cbEssential.isChecked();

        Map<String, Object> data = new HashMap<>();
        data.put("type", income ? "income" : "expense");
        data.put("amount", amount);
        data.put("category", category);
        data.put("date", savedDate);
        data.put("note", noteText);
        if (!income) {
            data.put("priority", sbPriority.getProgress() + 1);
            data.put("essential", editId == null ? essential : essentialFlag);
        }

        btnSave.setEnabled(false);
        if (editId == null) {
            whenSaved(transactions().add(data), () -> {
                String label = noteText.isEmpty() ? category : noteText;
                onNewSaved(label, amount, income);
                if (!income) afterExpenseSaved(amount, category, essential, savedDate);
            });
        } else {
            whenSaved(transactions().document(editId).set(data), this::onEditSaved);
        }
    }

    private void afterExpenseSaved(long amount, String category, boolean essential, Date date) {
        if (essential) {
            reduceReserved(amount);
        }
        if (!date.before(FinanceUtil.monthStart()) && date.before(FinanceUtil.nextMonthStart())) {
            checkBudget(category, amount);
        }
    }

    private void reduceReserved(long amount) {
        DocumentReference ref = db.collection("users").document(user.getUid())
                .collection("settings").document("finance");
        ref.get().addOnSuccessListener(doc -> {
            Long reserved = doc.getLong("reservedExpenses");
            if (!doc.exists() || reserved == null || reserved <= 0) {
                Toast.makeText(this,
                        "No reserved essentials to reduce. Set them in the Daily tab first.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            long reduced = Math.min(reserved, amount);
            ref.update("reservedExpenses", reserved - reduced)
                    .addOnSuccessListener(v -> Toast.makeText(this,
                            "Reserved essentials reduced by " + FinanceUtil.rupiah(reduced),
                            Toast.LENGTH_SHORT).show());
        }).addOnFailureListener(e -> Toast.makeText(this,
                "Could not update reserved essentials: " + e.getMessage(),
                Toast.LENGTH_LONG).show());
    }

    private void checkBudget(String category, long amount) {
        db.collection("users").document(user.getUid()).collection("budgets")
                .document(FinanceUtil.currentPeriod() + "_" + category)
                .get()
                .addOnSuccessListener(budgetDoc -> {
                    Long limit = budgetDoc.getLong("limitAmount");
                    if (!budgetDoc.exists() || limit == null || limit <= 0) return;

                    transactions()
                            .whereGreaterThanOrEqualTo("date", FinanceUtil.monthStart())
                            .whereLessThan("date", FinanceUtil.nextMonthStart())
                            .get()
                            .addOnSuccessListener(snap -> {
                                long spent = 0;
                                for (DocumentSnapshot d : snap.getDocuments()) {
                                    Long a = d.getLong("amount");
                                    if (a == null
                                            || !"expense".equals(d.getString("type"))
                                            || !category.equals(d.getString("category"))) {
                                        continue;
                                    }
                                    spent += a;
                                }

                                int now = FinanceUtil.percent(spent, limit);
                                int before = FinanceUtil.percent(spent - amount, limit);
                                String usage = FinanceUtil.rupiah(spent) + " of "
                                        + FinanceUtil.rupiah(limit);

                                if (now >= 100 && before < 100) {
                                    showBudgetAlert("Budget limit reached",
                                            category + " has reached its monthly budget ("
                                                    + usage + ").");
                                } else if (now >= 80 && before < 80) {
                                    showBudgetAlert("Budget warning",
                                            category + " is at " + now
                                                    + "% of its monthly budget (" + usage + ").");
                                }
                            });
                });
    }

    private void showBudgetAlert(String title, String message) {
        if (isFinishing() || isDestroyed()) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void whenSaved(Task<?> task, Runnable onSuccess) {
        final boolean[] done = {false};
        Runnable proceed = () -> {
            if (done[0]) return;
            done[0] = true;
            onSuccess.run();
        };

        task.addOnSuccessListener(result -> proceed.run());
        task.addOnFailureListener(e -> {
            if (done[0]) {
                Toast.makeText(this, "Could not sync to the server: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            } else {
                done[0] = true;
                onFailed(e);
            }
        });
        new Handler(Looper.getMainLooper()).postDelayed(proceed, 3000);
    }

    private void onNewSaved(String label, long amount, boolean income) {
        btnSave.setEnabled(true);
        tvSavedSummary.setText(label + " · " + (income ? "+" : "-") + FinanceUtil.rupiah(amount));
        scrollTxForm.setVisibility(View.GONE);
        layoutSavedConfirmation.setVisibility(View.VISIBLE);
    }

    private void onEditSaved() {
        btnSave.setEnabled(true);
        Toast.makeText(this, "Transaction updated", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void onFailed(Exception e) {
        btnSave.setEnabled(true);
        Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete transaction?")
                .setMessage("This transaction will be permanently deleted.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        whenSaved(transactions().document(editId).delete(), () -> {
                            Toast.makeText(this, "Transaction deleted",
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        }))
                .show();
    }

    private void clearForm() {
        etAmount.setText("");
        etNote.setText("");
        tvAmountError.setVisibility(View.GONE);
        sbPriority.setProgress(2);
        cbEssential.setChecked(false);
        selectedDate.setTime(new Date());
        etDate.setText(dateFormat.format(selectedDate.getTime()));
        switchType(isIncomeMode, null);
    }
}
