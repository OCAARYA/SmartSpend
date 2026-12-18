package com.example.smartspend;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * Four-story first-time onboarding flow guiding users to Welcome.
 */
public class OnboardingActivity extends AppCompatActivity {

    private static final int TOTAL_STEPS = 4;

    private int stepIndex = 0;

    private TextView tvStepCount;
    private TextView tvStoryKicker;
    private TextView tvStoryHeadline;
    private TextView tvStoryDesc;
    private View storyStage;
    private View[] visuals;
    private View[] dots;
    private MaterialButton btnBack;
    private MaterialButton btnNext;

    private int[] kickers;
    private int[] headlines;
    private int[] descriptions;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        tvStepCount = findViewById(R.id.tvStepCount);
        tvStoryKicker = findViewById(R.id.tvStoryKicker);
        tvStoryHeadline = findViewById(R.id.tvStoryHeadline);
        tvStoryDesc = findViewById(R.id.tvStoryDesc);
        storyStage = findViewById(R.id.storyStage);
        btnBack = findViewById(R.id.btnBack);
        btnNext = findViewById(R.id.btnNext);

        visuals = new View[]{
                findViewById(R.id.storyVisual1),
                findViewById(R.id.storyVisual2),
                findViewById(R.id.storyVisual3),
                findViewById(R.id.storyVisual4)
        };
        dots = new View[]{
                findViewById(R.id.dot0),
                findViewById(R.id.dot1),
                findViewById(R.id.dot2),
                findViewById(R.id.dot3)
        };

        kickers = new int[]{
                R.string.onboarding_story1_kicker,
                R.string.onboarding_story2_kicker,
                R.string.onboarding_story3_kicker,
                R.string.onboarding_story4_kicker
        };
        headlines = new int[]{
                R.string.onboarding_story1_title,
                R.string.onboarding_story2_title,
                R.string.onboarding_story3_title,
                R.string.onboarding_story4_title
        };
        descriptions = new int[]{
                R.string.onboarding_story1_desc,
                R.string.onboarding_story2_desc,
                R.string.onboarding_story3_desc,
                R.string.onboarding_story4_desc
        };

        findViewById(R.id.btnSkip).setOnClickListener(v -> completeAndContinue());
        btnBack.setOnClickListener(v -> {
            if (stepIndex > 0) {
                showStep(stepIndex - 1, true);
            }
        });
        btnNext.setOnClickListener(v -> {
            if (stepIndex < TOTAL_STEPS - 1) {
                showStep(stepIndex + 1, true);
            } else {
                completeAndContinue();
            }
        });

        for (int i = 0; i < dots.length; i++) {
            final int target = i;
            dots[i].setOnClickListener(v -> showStep(target, true));
        }

        showStep(0, false);
    }

    private void showStep(int index, boolean animate) {
        stepIndex = index;

        tvStepCount.setText(getString(R.string.onboarding_step_count, stepIndex + 1, TOTAL_STEPS));
        tvStoryKicker.setText(kickers[stepIndex]);
        tvStoryHeadline.setText(headlines[stepIndex]);
        tvStoryDesc.setText(descriptions[stepIndex]);

        for (int i = 0; i < visuals.length; i++) {
            visuals[i].setVisibility(i == stepIndex ? View.VISIBLE : View.GONE);
        }

        float density = getResources().getDisplayMetrics().density;
        int dotHeight = Math.round(8 * density);
        int activeWidth = Math.round(28 * density);
        int inactiveWidth = Math.round(8 * density);
        int gap = Math.round(8 * density);

        for (int i = 0; i < dots.length; i++) {
            boolean active = i == stepIndex;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    active ? activeWidth : inactiveWidth, dotHeight);
            if (i > 0) lp.setMarginStart(gap);
            dots[i].setLayoutParams(lp);
            dots[i].setBackgroundResource(active ? R.drawable.bg_dot_mint : R.drawable.bg_dot_muted);
        }

        boolean isLast = stepIndex == TOTAL_STEPS - 1;
        btnBack.setVisibility(stepIndex > 0 ? View.VISIBLE : View.GONE);
        btnNext.setText(isLast ? R.string.onboarding_get_started : R.string.onboarding_next);

        if (animate) {
            float slidePx = 12f * density;
            storyStage.animate().cancel();
            storyStage.setAlpha(0f);
            storyStage.setTranslationY(slidePx);
            storyStage.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(320L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void completeAndContinue() {
        PrefsHelper.setHasSeenOnboarding(this, true);
        startActivity(new Intent(this, WelcomeActivity.class));
        finish();
    }
}
