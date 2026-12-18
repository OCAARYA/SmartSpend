package com.example.smartspend;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.List;

/**
 * Animated splash screen that routes users according to auth and onboarding state.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long DELAY_MASCOT_MS = 0L;
    private static final long DELAY_TEXT_MS = 620L;
    private static final long DELAY_EXIT_MS = 2350L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Animator> runningAnimators = new ArrayList<>();
    private boolean navigated = false;

    private View splashRoot;
    private View viewSplashHalo;
    private View mascotStage;
    private View ivSplashMascot;
    private View viewCoinShine;
    private View layoutSplashText;
    private View[] sparkles;

    private final Runnable mascotRunnable = this::startMascotPhase;
    private final Runnable textRunnable = this::startTextPhase;
    private final Runnable exitRunnable = this::exitAndNavigate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSplashScreen().setOnExitAnimationListener(splashScreenView ->
                    splashScreenView.animate()
                            .alpha(0f)
                            .setDuration(180L)
                            .withEndAction(splashScreenView::remove)
                            .start());
        }
        setContentView(R.layout.activity_splash);

        splashRoot = findViewById(R.id.splashRoot);
        viewSplashHalo = findViewById(R.id.viewSplashHalo);
        mascotStage = findViewById(R.id.mascotStage);
        mascotStage.setClipToOutline(true);
        ivSplashMascot = findViewById(R.id.ivSplashMascot);
        viewCoinShine = findViewById(R.id.viewCoinShine);
        layoutSplashText = findViewById(R.id.layoutSplashText);
        sparkles = new View[]{
                findViewById(R.id.sparkle1),
                findViewById(R.id.sparkle2),
                findViewById(R.id.sparkle3),
                findViewById(R.id.sparkle4)
        };

        splashRoot.setOnClickListener(v -> exitAndNavigate());

        handler.postDelayed(mascotRunnable, DELAY_MASCOT_MS);
        handler.postDelayed(textRunnable, DELAY_TEXT_MS);
        handler.postDelayed(exitRunnable, DELAY_EXIT_MS);
    }

    private void startMascotPhase() {
        if (isFinishing() || isDestroyed()) return;

        viewSplashHalo.animate()
                .alpha(1f)
                .setDuration(600L)
                .start();

        // Mascot spring bounce-in
        float bounceOffset = 28f * getResources().getDisplayMetrics().density;
        mascotStage.setTranslationY(bounceOffset);
        mascotStage.setScaleX(0.84f);
        mascotStage.setScaleY(0.84f);

        ObjectAnimator bounce = ObjectAnimator.ofPropertyValuesHolder(
                mascotStage,
                PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, bounceOffset, 0f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.84f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.84f, 1f)
        );
        bounce.setDuration(680L);
        bounce.setInterpolator(new OvershootInterpolator(1.4f));
        bounce.start();
        runningAnimators.add(bounce);

        // Gentle idle float on mascot
        float floatDelta = 5f * getResources().getDisplayMetrics().density;
        ObjectAnimator idleFloat = ObjectAnimator.ofFloat(
                ivSplashMascot, View.TRANSLATION_Y, 0f, -floatDelta, 0f);
        idleFloat.setDuration(2800L);
        idleFloat.setStartDelay(550L);
        idleFloat.setRepeatCount(ValueAnimator.INFINITE);
        idleFloat.start();
        runningAnimators.add(idleFloat);

        // Golden sparkle twinkle loops
        long[] delays = {0L, 350L, 650L, 220L};
        for (int i = 0; i < sparkles.length; i++) {
            View star = sparkles[i];
            ObjectAnimator twinkle = ObjectAnimator.ofPropertyValuesHolder(
                    star,
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.25f, 1f, 0.25f),
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 0.78f, 1.15f, 0.78f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.78f, 1.15f, 0.78f),
                    PropertyValuesHolder.ofFloat(View.ROTATION, 0f, 12f, 0f)
            );
            twinkle.setDuration(1900L);
            twinkle.setStartDelay(delays[i]);
            twinkle.setRepeatCount(ValueAnimator.INFINITE);
            twinkle.start();
            runningAnimators.add(twinkle);
        }

        // Subtle coin shine sweep
        float density = getResources().getDisplayMetrics().density;
        ObjectAnimator shineMove = ObjectAnimator.ofFloat(
                viewCoinShine, View.TRANSLATION_X, -90f * density, 220f * density);
        ObjectAnimator shineAlpha = ObjectAnimator.ofFloat(
                viewCoinShine, View.ALPHA, 0f, 0.75f, 0f);
        AnimatorSet shineSet = new AnimatorSet();
        shineSet.playTogether(shineMove, shineAlpha);
        shineSet.setDuration(1600L);
        shineSet.setStartDelay(450L);
        shineSet.start();
        runningAnimators.add(shineSet);
    }

    private void startTextPhase() {
        if (isFinishing() || isDestroyed()) return;
        layoutSplashText.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(460L)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void exitAndNavigate() {
        if (navigated || isFinishing() || isDestroyed()) return;
        navigated = true;

        handler.removeCallbacks(mascotRunnable);
        handler.removeCallbacks(textRunnable);
        handler.removeCallbacks(exitRunnable);

        splashRoot.animate()
                .alpha(0f)
                .setDuration(300L)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        routeNext();
                    }
                })
                .start();
    }

    private void routeNext() {
        if (isFinishing() || isDestroyed()) return;

        boolean loggedIn = FirebaseAuth.getInstance().getCurrentUser() != null;
        Class<?> target;
        if (loggedIn) {
            target = DashboardActivity.class;
        } else if (PrefsHelper.hasSeenOnboarding(this)) {
            target = LoginActivity.class;
        } else {
            target = OnboardingActivity.class;
        }

        startActivity(new Intent(this, target));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        for (Animator anim : runningAnimators) {
            anim.cancel();
        }
        runningAnimators.clear();
        super.onDestroy();
    }
}
