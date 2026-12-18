package com.example.smartspend;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * Student registration screen creating a Firebase Auth user and Firestore user profile.
 */
public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirm;
    private TextInputEditText etName, etEmail, etPassword, etConfirm;
    private MaterialButton btnRegister;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();

        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirm = findViewById(R.id.tilConfirm);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);
        btnRegister = findViewById(R.id.btnRegister);
        TextView tvGoLogin = findViewById(R.id.tvGoLogin);

        styleLinkSpan(tvGoLogin, "Log In");

        findViewById(R.id.btnBackRegister).setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> attemptRegister());
        tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void styleLinkSpan(TextView textView, String highlight) {
        String full = textView.getText().toString();
        int idx = full.indexOf(highlight);
        if (idx < 0) return;
        SpannableString span = new SpannableString(full);
        span.setSpan(
                new ForegroundColorSpan(ContextCompat.getColor(this, R.color.brand_mint)),
                idx,
                idx + highlight.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );
        span.setSpan(
                new StyleSpan(android.graphics.Typeface.BOLD),
                idx,
                idx + highlight.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );
        textView.setText(span);
    }

    private void attemptRegister() {
        String name = String.valueOf(etName.getText()).trim();
        String email = String.valueOf(etEmail.getText()).trim();
        String password = String.valueOf(etPassword.getText());
        String confirm = String.valueOf(etConfirm.getText());

        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirm.setError(null);

        if (name.isEmpty()) {
            tilName.setError(getString(R.string.err_name_required));
            return;
        }
        if (email.isEmpty()) {
            tilEmail.setError(getString(R.string.err_email_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.err_email_invalid));
            return;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(R.string.err_password_required));
            return;
        }
        if (password.length() < 6) {
            tilPassword.setError(getString(R.string.err_password_short));
            return;
        }
        if (!password.equals(confirm)) {
            tilConfirm.setError(getString(R.string.err_password_mismatch));
            return;
        }

        btnRegister.setEnabled(false);
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (result.getUser() == null) {
                        btnRegister.setEnabled(true);
                        return;
                    }
                    String uid = result.getUser().getUid();
                    PrefsHelper.setCachedUserName(this, uid, name);
                    Map<String, Object> user = new HashMap<>();
                    user.put("name", name);
                    user.put("email", email);

                    FirebaseFirestore.getInstance()
                            .collection("users").document(uid)
                            .set(user)
                            .addOnCompleteListener(task -> {
                                PrefsHelper.setHasSeenOnboarding(this, true);
                                goToDashboard();
                            });
                })
                .addOnFailureListener(e -> {
                    btnRegister.setEnabled(true);
                    Toast.makeText(this,
                            getString(R.string.err_register_failed, e.getMessage()),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
