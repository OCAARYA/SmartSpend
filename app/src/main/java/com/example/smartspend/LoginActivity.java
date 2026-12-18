package com.example.smartspend;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

/**
 * Email/password login screen with Firebase Authentication and password reset sheet.
 */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() != null) {
            goToDashboard();
            return;
        }

        setContentView(R.layout.activity_login);

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        TextView tvGoRegister = findViewById(R.id.tvGoRegister);
        TextView tvForgot = findViewById(R.id.tvForgot);

        styleLinkSpan(tvGoRegister, "Create Account");

        findViewById(R.id.btnBackLogin).setOnClickListener(v -> {
            if (isTaskRoot()) {
                startActivity(new Intent(this, WelcomeActivity.class));
                finish();
            } else {
                finish();
            }
        });

        tvForgot.setOnClickListener(v -> showForgotPasswordSheet());
        btnLogin.setOnClickListener(v -> attemptLogin());
        tvGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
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

    private void attemptLogin() {
        String email = String.valueOf(etEmail.getText()).trim();
        String password = String.valueOf(etPassword.getText());

        tilEmail.setError(null);
        tilPassword.setError(null);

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

        btnLogin.setEnabled(false);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    PrefsHelper.setHasSeenOnboarding(this, true);
                    goToDashboard();
                })
                .addOnFailureListener(e -> {
                    btnLogin.setEnabled(true);
                    Toast.makeText(this, R.string.err_login_failed,
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showForgotPasswordSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_forgot_password, null);
        dialog.setContentView(view);

        TextInputLayout tilResetEmail = view.findViewById(R.id.tilResetEmail);
        TextInputEditText etResetEmail = view.findViewById(R.id.etResetEmail);
        MaterialButton btnSendReset = view.findViewById(R.id.btnSendReset);
        MaterialButton btnResetDone = view.findViewById(R.id.btnResetDone);
        View layoutResetForm = view.findViewById(R.id.layoutResetForm);
        View layoutResetSent = view.findViewById(R.id.layoutResetSent);
        TextView tvResetSentMessage = view.findViewById(R.id.tvResetSentMessage);

        String prefill = String.valueOf(etEmail.getText()).trim();
        if (!prefill.isEmpty()) {
            etResetEmail.setText(prefill);
        }

        btnSendReset.setOnClickListener(v -> {
            String email = String.valueOf(etResetEmail.getText()).trim();
            tilResetEmail.setError(null);
            if (email.isEmpty()) {
                tilResetEmail.setError(getString(R.string.err_email_required));
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilResetEmail.setError(getString(R.string.err_email_invalid));
                return;
            }
            btnSendReset.setEnabled(false);
            auth.sendPasswordResetEmail(email)
                    .addOnSuccessListener(unused -> {
                        if (!dialog.isShowing()) return;
                        layoutResetForm.setVisibility(View.GONE);
                        layoutResetSent.setVisibility(View.VISIBLE);
                        tvResetSentMessage.setText(getString(R.string.reset_sent));
                        Toast.makeText(this, R.string.reset_sent, Toast.LENGTH_LONG).show();
                    })
                    .addOnFailureListener(e -> {
                        btnSendReset.setEnabled(true);
                        Toast.makeText(this,
                                getString(R.string.err_reset_failed, e.getMessage()),
                                Toast.LENGTH_LONG).show();
                    });
        });

        btnResetDone.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
