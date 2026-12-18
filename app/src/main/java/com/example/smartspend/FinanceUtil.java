package com.example.smartspend;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.core.content.ContextCompat;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class FinanceUtil {

    private static final Locale ID = new Locale("id", "ID");

    public static String rupiah(long value) {
        String sign = value < 0 ? "-" : "";
        return sign + "Rp" + formatNumber(Math.abs(value));
    }

    public static String formatNumber(long value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(ID);
        symbols.setGroupingSeparator('.');
        NumberFormat nf = NumberFormat.getIntegerInstance(ID);
        if (nf instanceof DecimalFormat) {
            ((DecimalFormat) nf).setDecimalFormatSymbols(symbols);
        }
        nf.setGroupingUsed(true);
        return nf.format(value);
    }

    public static String extractDigits(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String formatInputDigits(String rawInput) {
        String digits = extractDigits(rawInput);
        if (digits.isEmpty()) return "";
        digits = digits.replaceFirst("^0+(?=\\d)", "");
        try {
            return formatNumber(Long.parseLong(digits));
        } catch (NumberFormatException e) {
            return digits;
        }
    }

    public static Long parseFormattedAmount(String displayInput) {
        String digits = extractDigits(displayInput);
        if (digits.isEmpty()) return null;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String compactRupiah(long value) {
        long abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs >= 1_000_000L) {
            String formatted = String.format(Locale.US, "%.1f", abs / 1_000_000.0);
            if (formatted.endsWith(".0")) {
                formatted = formatted.substring(0, formatted.length() - 2);
            }
            return sign + "Rp" + formatted + "M";
        }
        if (abs >= 1_000L) {
            long k = Math.round(abs / 1_000.0);
            return sign + "Rp" + k + "K";
        }
        return sign + "Rp" + abs;
    }

    // Returns the current period, for example: "2026-11"
    public static String currentPeriod() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1);
    }

    // Returns the previous period, for example: "2026-10" when the current month is November 2026
    public static String previousPeriod() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -1);

        return String.format(Locale.US, "%04d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1);
    }

    public static Date todayStart() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    public static Date monthStart() {
        Calendar c = Calendar.getInstance();
        c.setTime(todayStart());
        c.set(Calendar.DAY_OF_MONTH, 1);
        return c.getTime();
    }

    public static Date nextMonthStart() {
        Calendar c = Calendar.getInstance();
        c.setTime(monthStart());
        c.add(Calendar.MONTH, 1);
        return c.getTime();
    }

    public static Date daysFromToday(int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(todayStart());
        c.add(Calendar.DAY_OF_MONTH, days);
        return c.getTime();
    }

    // Returns the number of days from today until the target date (minimum 0)
    public static long daysUntil(Date target) {
        long diff = target.getTime() - todayStart().getTime();
        return Math.max(0, Math.round(diff / 86400000.0));
    }

    // Live Indonesian thousand-separator formatter for transaction amount input while preserving cursor position.
    public static void rupiahInput(EditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            private boolean busy = false;
            private int deletedDotAt = -1;
            private int digitsBeforeCursor = 0;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (busy) return;
                if (count == 1 && after == 0 && start >= 0 && start < s.length()
                        && s.charAt(start) == '.') {
                    deletedDotAt = start;
                } else {
                    deletedDotAt = -1;
                }
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (busy) return;
                int cursor = Math.max(0, Math.min(start + count, s.length()));
                int digits = 0;
                for (int i = 0; i < cursor; i++) {
                    char c = s.charAt(i);
                    if (c >= '0' && c <= '9') digits++;
                }
                if (deletedDotAt > 0 && cursor >= deletedDotAt && digits > 0) {
                    digits--;
                }
                digitsBeforeCursor = digits;
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (busy) return;

                String raw = s.toString();
                if (deletedDotAt > 0 && deletedDotAt <= raw.length()) {
                    raw = raw.substring(0, deletedDotAt - 1) + raw.substring(deletedDotAt);
                }
                deletedDotAt = -1;

                String rawDigits = extractDigits(raw);
                int leadingZeros = 0;
                while (leadingZeros < rawDigits.length() - 1
                        && rawDigits.charAt(leadingZeros) == '0') {
                    leadingZeros++;
                }

                String formatted = formatInputDigits(rawDigits);
                int targetDigitsBefore = Math.max(0, digitsBeforeCursor - leadingZeros);

                int newCursor = 0;
                if (targetDigitsBefore > 0 && !formatted.isEmpty()) {
                    int seenDigits = 0;
                    for (int i = 0; i < formatted.length(); i++) {
                        char c = formatted.charAt(i);
                        if (c >= '0' && c <= '9') {
                            seenDigits++;
                            if (seenDigits == targetDigitsBefore) {
                                newCursor = i + 1;
                                break;
                            }
                        }
                    }
                    if (seenDigits < targetDigitsBefore) {
                        newCursor = formatted.length();
                    }
                }

                if (!formatted.equals(s.toString())) {
                    busy = true;
                    s.replace(0, s.length(), formatted);
                    int clamped = Math.max(0, Math.min(newCursor, s.length()));
                    editText.setSelection(clamped);
                    busy = false;
                }
            }
        });
    }

    // For money fields: never empty. A lone "0" is shown in muted hint color (so the "Rp" prefix
    // is always visible), leading zeros are removed, and the "0" is selected so typing replaces it.
    public static void moneyField(EditText editText) {
        final Context context = editText.getContext();
        final int muted = ContextCompat.getColor(context, R.color.text_hint);
        final int active = ContextCompat.getColor(context, R.color.text_primary);

        editText.addTextChangedListener(new TextWatcher() {
            private boolean busy = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                if (busy) return;

                String text = s.toString();
                String fixed = text.replaceFirst("^0+(?=\\d)", "");
                if (fixed.isEmpty()) fixed = "0";

                if (!fixed.equals(text)) {
                    busy = true;
                    editText.setText(fixed);
                    if (fixed.equals("0")) {
                        editText.selectAll();
                    } else {
                        editText.setSelection(fixed.length());
                    }
                    busy = false;
                }
                editText.setTextColor(fixed.equals("0") ? muted : active);
            }
        });

        editText.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) editText.post(editText::selectAll);
        });

        // Trigger once so the starting value is formatted
        String start = String.valueOf(editText.getText());
        editText.setText(start.isEmpty() ? "0" : start);
    }

    public static int percent(long spent, long limit) {
        if (limit <= 0) return 0;
        return (int) Math.min(999, spent * 100 / limit);
    }

    public static String friendlyDateLabel(Date date) {
        if (date == null) return "";
        Calendar target = Calendar.getInstance();
        target.setTime(date);
        Calendar today = Calendar.getInstance();
        if (isSameDay(target, today)) return "Today";
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_MONTH, -1);
        if (isSameDay(target, yesterday)) return "Yesterday";
        return new SimpleDateFormat("MMM d", Locale.ENGLISH).format(date);
    }

    public static boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    public static String initials(String fullName) {
        if (fullName == null) return "SP";
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) return "SP";
        String[] parts = trimmed.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && sb.length() < 2; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)));
            }
        }
        return sb.length() == 0 ? "SP" : sb.toString();
    }
}