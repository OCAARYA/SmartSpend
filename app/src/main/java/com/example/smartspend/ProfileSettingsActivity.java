package com.example.smartspend;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Profile & Settings screen providing account info, theme switcher, shortcuts, and logout.
 */
public class ProfileSettingsActivity extends AppCompatActivity {

    private TextView tvProfileName, tvProfileEmail, tvThemeLight, tvThemeDark;
    private View btnThemeLight, btnThemeDark;
    private FirebaseUser user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile_settings);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }

        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        btnThemeLight = findViewById(R.id.btnThemeLight);
        btnThemeDark = findViewById(R.id.btnThemeDark);
        tvThemeLight = findViewById(R.id.tvThemeLight);
        tvThemeDark = findViewById(R.id.tvThemeDark);

        if (user.getEmail() != null) {
            tvProfileEmail.setText(user.getEmail());
        }
        String cachedName = PrefsHelper.getCachedUserName(this, user.getUid());
        if (!cachedName.isEmpty()) {
            tvProfileName.setText(cachedName);
        } else if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
            tvProfileName.setText(user.getDisplayName().trim());
        }

        findViewById(R.id.btnBackProfile).setOnClickListener(v -> finish());

        btnThemeLight.setOnClickListener(v -> selectTheme(PrefsHelper.THEME_LIGHT));
        btnThemeDark.setOnClickListener(v -> selectTheme(PrefsHelper.THEME_DARK));

        findViewById(R.id.rowProfileHistory).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        findViewById(R.id.rowRelaunchSplash).setOnClickListener(v -> {
            Intent intent = new Intent(this, SplashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.rowResetOnboarding).setOnClickListener(v -> confirmResetOnboarding());

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            PrefsHelper.setHasSeenOnboarding(this, true);
            FirebaseAuth.getInstance().signOut();
            goToLogin();
        });

        updateThemeButtons();
        loadProfileFromFirestore();
    }

    private void loadProfileFromFirestore() {
        FirebaseFirestore.getInstance()
                .collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("name");
                    String email = doc.getString("email");
                    if (name != null && !name.trim().isEmpty()) {
                        String trimmed = name.trim();
                        PrefsHelper.setCachedUserName(this, user.getUid(), trimmed);
                        tvProfileName.setText(trimmed);
                    }
                    if (email != null && !email.trim().isEmpty()) {
                        tvProfileEmail.setText(email.trim());
                    }
                });
    }

    private void selectTheme(String theme) {
        if (theme.equals(PrefsHelper.getSelectedTheme(this))) return;
        PrefsHelper.setTheme(this, theme);
        updateThemeButtons();
    }

    private void updateThemeButtons() {
        boolean dark = PrefsHelper.isDarkMode(this);
        btnThemeLight.setBackgroundResource(
                dark ? R.drawable.bg_theme_option_inactive : R.drawable.bg_theme_option_active);
        btnThemeDark.setBackgroundResource(
                dark ? R.drawable.bg_theme_option_active : R.drawable.bg_theme_option_inactive);

        tvThemeLight.setTextColor(ContextCompat.getColor(
                this, dark ? R.color.text_secondary : R.color.text_primary));
        tvThemeDark.setTextColor(ContextCompat.getColor(
                this, dark ? R.color.brand_mint : R.color.text_secondary));
    }

    private void confirmResetOnboarding() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset onboarding?")
                .setMessage("This will sign out of your current session and replay the first-time onboarding flow on launch.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (dialog, which) -> {
                    PrefsHelper.setHasSeenOnboarding(this, false);
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(this, SplashActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
