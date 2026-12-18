package com.example.smartspend;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Safe-to-Spend daily spending limit calculator and settings screen backed by Firestore.
 */
public class SafeSpendActivity extends AppCompatActivity {

    public static final long TIGHT_LIMIT_THRESHOLD = 20_000L;

    public static final class DailyCalculation {
        public final boolean valid;
        public final long disposableBalance;
        public final long dailyLimit;
        public final boolean tightLimit;
        public final String errorMessage;

        private DailyCalculation(boolean valid, long disposableBalance, long dailyLimit,
                                 boolean tightLimit, String errorMessage) {
            this.valid = valid;
            this.disposableBalance = disposableBalance;
            this.dailyLimit = dailyLimit;
            this.tightLimit = tightLimit;
            this.errorMessage = errorMessage;
        }

        public static DailyCalculation compute(long balance, long reserved, long days) {
            if (balance < 0 || reserved < 0) {
                return new DailyCalculation(false, 0, 0, false,
                        "Enter valid non-negative amounts for balance and reserved expenses.");
            }
            if (days <= 0) {
                return new DailyCalculation(false, 0, 0, false,
                        "Enter at least 1 remaining day until your next allowance.");
            }
            long available = balance - reserved;
            if (available < 0) {
                return new DailyCalculation(false, available, 0, false,
                        "Reserved essential expenses exceed your available balance by "
                                + FinanceUtil.rupiah(Math.abs(available)) + ".");
            }
            long daily = Math.max(0, Math.round((double) available / days));
            return new DailyCalculation(true, available, daily,
                    daily < TIGHT_LIMIT_THRESHOLD, null);
        }
    }

    private FirebaseUser user;
    private FirebaseFirestore db;

    private View layoutSafeSpendLoading, layoutSafeSpendContent;
    private View cardHeroResult, viewHeroDivider, layoutHeroValidFooter, layoutHeroErrorFooter;
    private View tvWarning, rowCalcVerified;
    private TextView tvHeroLabel, tvResult, tvResultUnit, tvPoolSummary, tvDaysSummary, tvHeroError;
    private TextView tvUseDashboard, tvFormula, tvSimulation;
    private EditText etBalance, etReserved, etDays, etSpend;

    private long dashboardBalance = 0L;
    private long loadedReserved = 0L;
    private long loadedDays = 30L;
    private boolean balanceLoaded = false;
    private boolean settingsLoaded = false;
    private boolean hasLoadedOnce = false;
    private boolean isPopulatingInitial = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_safe_spend);

        BottomNav.setup(this, R.id.navDaily);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        layoutSafeSpendLoading = findViewById(R.id.layoutSafeSpendLoading);
        layoutSafeSpendContent = findViewById(R.id.layoutSafeSpendContent);
        cardHeroResult = findViewById(R.id.cardHeroResult);
        viewHeroDivider = findViewById(R.id.viewHeroDivider);
        layoutHeroValidFooter = findViewById(R.id.layoutHeroValidFooter);
        layoutHeroErrorFooter = findViewById(R.id.layoutHeroErrorFooter);
        tvHeroLabel = findViewById(R.id.tvHeroLabel);
        tvResult = findViewById(R.id.tvResult);
        tvResultUnit = findViewById(R.id.tvResultUnit);
        tvPoolSummary = findViewById(R.id.tvPoolSummary);
        tvDaysSummary = findViewById(R.id.tvDaysSummary);
        tvHeroError = findViewById(R.id.tvHeroError);
        tvWarning = findViewById(R.id.tvWarning);
        rowCalcVerified = findViewById(R.id.rowCalcVerified);
        tvUseDashboard = findViewById(R.id.tvUseDashboard);
        tvFormula = findViewById(R.id.tvFormula);
        tvSimulation = findViewById(R.id.tvSimulation);

        etBalance = findViewById(R.id.etBalance);
        etReserved = findViewById(R.id.etReserved);
        etDays = findViewById(R.id.etDays);
        etSpend = findViewById(R.id.etSpend);

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                if (!isPopulatingInitial && hasLoadedOnce) {
                    calculate();
                }
            }
        };

        FinanceUtil.rupiahInput(etBalance);
        FinanceUtil.rupiahInput(etReserved);
        FinanceUtil.rupiahInput(etSpend);

        etBalance.addTextChangedListener(watcher);
        etReserved.addTextChangedListener(watcher);
        etDays.addTextChangedListener(watcher);
        etSpend.addTextChangedListener(watcher);

        findViewById(R.id.btnUseDashboard).setOnClickListener(v -> {
            setNumber(etBalance, dashboardBalance);
            calculate();
        });
        findViewById(R.id.btnSaveSettings).setOnClickListener(v -> saveSettings());

        loadBalance();
        loadSettings();
    }

    private void loadBalance() {
        db.collection("users").document(user.getUid()).collection("transactions")
                .get()
                .addOnSuccessListener(snap -> {
                    long balance = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Long amount = d.getLong("amount");
                        String type = d.getString("type");
                        if (amount == null || type == null) continue;
                        balance += "income".equals(type) ? amount : -amount;
                    }
                    dashboardBalance = Math.max(0, balance);
                })
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    balanceLoaded = true;
                    applyInitialDataIfReady();
                });
    }

    private void loadSettings() {
        db.collection("users").document(user.getUid())
                .collection("settings").document("finance")
                .get()
                .addOnSuccessListener(doc -> {
                    Long reserved = doc.getLong("reservedExpenses");
                    Date next = doc.getDate("nextAllowanceDate");
                    loadedReserved = reserved == null ? 0L : Math.max(0L, reserved);
                    loadedDays = next == null ? 30L : FinanceUtil.daysUntil(next);
                })
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    settingsLoaded = true;
                    applyInitialDataIfReady();
                });
    }

    private void applyInitialDataIfReady() {
        if (!balanceLoaded || !settingsLoaded) return;

        isPopulatingInitial = true;
        tvUseDashboard.setText("Use Dashboard (" + FinanceUtil.rupiah(dashboardBalance) + ")");
        setNumber(etBalance, dashboardBalance);
        setNumber(etReserved, loadedReserved);
        etDays.setText(String.valueOf(loadedDays));
        isPopulatingInitial = false;
        hasLoadedOnce = true;

        calculate();
        layoutSafeSpendLoading.setVisibility(View.GONE);
        layoutSafeSpendContent.setVisibility(View.VISIBLE);
    }

    private void saveSettings() {
        if (user == null) return;

        Long reserved = parseFormattedNonNegative(etReserved);
        Long days = parseNonNegative(etDays);

        if (reserved == null) {
            Toast.makeText(this, "Enter a valid reserved expenses amount", Toast.LENGTH_SHORT).show();
            return;
        }
        if (days == null || days < 1) {
            Toast.makeText(this, "Enter at least 1 day until your next allowance", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("reservedExpenses", reserved);
        data.put("nextAllowanceDate", FinanceUtil.daysFromToday(days.intValue()));

        db.collection("users").document(user.getUid())
                .collection("settings").document("finance")
                .set(data)
                .addOnSuccessListener(v -> Toast.makeText(this,
                        "Settings saved", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to save: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void calculate() {
        Long balanceVal = parseFormattedNonNegative(etBalance);
        Long reservedVal = parseFormattedNonNegative(etReserved);
        Long daysVal = parseNonNegative(etDays);
        Long spendVal = parseFormattedNonNegative(etSpend);

        if (balanceVal == null || reservedVal == null || daysVal == null) {
            showErrorState("Enter valid numbers for balance, reserved expenses, and remaining days.");
            tvSimulation.setText("-");
            return;
        }

        DailyCalculation calc = DailyCalculation.compute(balanceVal, reservedVal, daysVal);
        if (!calc.valid) {
            showErrorState(calc.errorMessage);
            tvSimulation.setText(daysVal <= 0
                    ? "Enter at least 1 day to simulate today's spending."
                    : "Adjust balance or reserved expenses to simulate.");
            return;
        }

        showValidState(balanceVal, reservedVal, daysVal, calc);

        long spend = spendVal == null ? 0L : spendVal;
        if (daysVal <= 1) {
            tvSimulation.setText("1 day left before allowance refresh.");
        } else {
            long afterSpend = Math.max(0, balanceVal - spend - reservedVal);
            long newDaily = Math.max(0, Math.round((double) afterSpend / (daysVal - 1)));
            tvSimulation.setText("Estimated limit for next " + (daysVal - 1)
                    + " days: " + FinanceUtil.rupiah(newDaily) + "/day");
        }
    }

    private void showValidState(long balance, long reserved, long days, DailyCalculation calc) {
        cardHeroResult.setBackgroundResource(R.drawable.bg_hero_gradient);
        tvHeroLabel.setTextColor(0xCCFFFFFF);
        tvResult.setText(FinanceUtil.rupiah(calc.dailyLimit));
        tvResult.setTextColor(ContextCompat.getColor(this, R.color.white));
        tvResultUnit.setTextColor(0xCCFFFFFF);
        viewHeroDivider.setBackgroundColor(0x26FFFFFF);

        layoutHeroValidFooter.setVisibility(View.VISIBLE);
        layoutHeroErrorFooter.setVisibility(View.GONE);
        tvPoolSummary.setText("Spendable: " + FinanceUtil.rupiah(calc.disposableBalance));
        tvDaysSummary.setText(days + (days == 1 ? " day left" : " days left"));

        tvWarning.setVisibility(calc.tightLimit ? View.VISIBLE : View.GONE);
        rowCalcVerified.setVisibility(View.VISIBLE);
        tvFormula.setText("(" + FinanceUtil.rupiah(balance) + " - "
                + FinanceUtil.rupiah(reserved) + ") / " + days + " = "
                + FinanceUtil.rupiah(calc.dailyLimit));
    }

    private void showErrorState(String message) {
        cardHeroResult.setBackgroundResource(R.drawable.bg_hero_error);
        tvHeroLabel.setTextColor(ContextCompat.getColor(this, R.color.brand_coral));
        tvResult.setText(FinanceUtil.rupiah(0));
        tvResult.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tvResultUnit.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        viewHeroDivider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider_subtle));

        layoutHeroValidFooter.setVisibility(View.GONE);
        layoutHeroErrorFooter.setVisibility(View.VISIBLE);
        tvHeroError.setText(message);

        tvWarning.setVisibility(View.GONE);
        rowCalcVerified.setVisibility(View.GONE);
    }

    private Long parseFormattedNonNegative(EditText editText) {
        String text = editText.getText().toString().trim();
        if (text.isEmpty()) return 0L;
        Long value = FinanceUtil.parseFormattedAmount(text);
        return (value == null || value < 0) ? null : value;
    }

    private Long parseNonNegative(EditText editText) {
        String text = editText.getText().toString().trim();
        if (text.isEmpty()) return 0L;
        try {
            long value = Long.parseLong(text);
            return value < 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void setNumber(EditText editText, long value) {
        editText.setText(value <= 0 ? "" : String.valueOf(value));
    }
}
