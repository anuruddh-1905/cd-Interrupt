package com.interruptcore;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.graphics.Color;
import android.view.Gravity;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;

public class OverlayActivity extends Activity {

    // ── Gauntlet stages ──────────────────────────────────────────────────────
    private static final int STAGE_BLOCK    = 0;  // initial block screen
    private static final int STAGE_HOLD     = 1;  // 15s continuous hold
    private static final int STAGE_TYPE     = 2;  // type the statement
    private static final int STAGE_COOLDOWN = 3;  // 15s cooldown

    private static final int    HOLD_SECONDS     = 15;
    private static final int    COOLDOWN_SECONDS = 15;
    private static final String REQUIRED_PHRASE  =
            "I am choosing distraction over work by myself.";

    private int currentStage = STAGE_BLOCK;

    // ── UI refs ───────────────────────────────────────────────────────────────
    private TextView    tvTitle;
    private TextView    tvSubtitle;
    private TextView    tvCountdown;
    private Button      btnAction;
    private EditText    etStatement;
    private LinearLayout root;

    // ── Timer + vibration ─────────────────────────────────────────────────────
    private CountDownTimer holdTimer;
    private CountDownTimer cooldownTimer;
    private Vibrator       vibrator;
    private int            holdSecondsLeft = HOLD_SECONDS;

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Keep screen on during entire gauntlet
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);

        buildUI();
        showStageBlock();
    }

    // ── UI Builder (programmatic — no XML layout needed) ─────────────────────

    private void buildUI() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);

        tvTitle = new TextView(this);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(28);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setPadding(0, 0, 0, 24);

        tvSubtitle = new TextView(this);
        tvSubtitle.setTextColor(Color.DKGRAY);
        tvSubtitle.setTextSize(14);
        tvSubtitle.setGravity(Gravity.CENTER);
        tvSubtitle.setPadding(0, 0, 0, 48);

        tvCountdown = new TextView(this);
        tvCountdown.setTextColor(Color.WHITE);
        tvCountdown.setTextSize(64);
        tvCountdown.setGravity(Gravity.CENTER);
        tvCountdown.setPadding(0, 0, 0, 48);
        tvCountdown.setVisibility(View.GONE);

        etStatement = new EditText(this);
        etStatement.setTextColor(Color.WHITE);
        etStatement.setHintTextColor(Color.DKGRAY);
        etStatement.setBackgroundColor(Color.parseColor("#111111"));
        etStatement.setTextSize(14);
        etStatement.setPadding(32, 24, 32, 24);
        etStatement.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // Block copy-paste
        etStatement.setCustomSelectionActionModeCallback(
                new android.view.ActionMode.Callback() {
                    public boolean onCreateActionMode(android.view.ActionMode m,
                                                      android.view.Menu menu) { return false; }
                    public boolean onPrepareActionMode(android.view.ActionMode m,
                                                       android.view.Menu menu) { return false; }
                    public boolean onActionItemClicked(android.view.ActionMode m,
                                                       android.view.MenuItem item) { return false; }
                    public void onDestroyActionMode(android.view.ActionMode m) {}
                });
        etStatement.setLongClickable(false);
        etStatement.setVisibility(View.GONE);

        btnAction = new Button(this);
        btnAction.setTextColor(Color.BLACK);
        btnAction.setBackgroundColor(Color.WHITE);
        btnAction.setTextSize(15);
        btnAction.setPadding(48, 32, 48, 32);

        root.addView(tvTitle);
        root.addView(tvSubtitle);
        root.addView(tvCountdown);
        root.addView(etStatement);
        root.addView(btnAction);

        setContentView(root);
    }

    // ── Stage 0: Block screen ─────────────────────────────────────────────────

    private void showStageBlock() {
        currentStage = STAGE_BLOCK;
        tvTitle.setText("This app is blocked.");
        tvSubtitle.setText("You started a focus session.\nThis app is off limits.");
        tvCountdown.setVisibility(View.GONE);
        etStatement.setVisibility(View.GONE);
        btnAction.setText("Give Up");
        btnAction.setOnClickListener(v -> showStageHold());
        btnAction.setOnTouchListener(null);
    }

    // ── Stage 1: 15-second continuous hold ───────────────────────────────────

    private void showStageHold() {
        currentStage = STAGE_HOLD;
        holdSecondsLeft = HOLD_SECONDS;

        tvTitle.setText("Hold to confirm.");
        tvSubtitle.setText("Keep your finger pressed for 15 seconds.\nLift it and it resets.");
        tvCountdown.setVisibility(View.VISIBLE);
        tvCountdown.setText(String.valueOf(HOLD_SECONDS));
        etStatement.setVisibility(View.GONE);
        btnAction.setText("Hold here");

        btnAction.setOnClickListener(null);
        btnAction.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startHoldTimer();
                    startVibration();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    resetHoldTimer();
                    stopVibration();
                    return true;
            }
            return false;
        });
    }

    private void startHoldTimer() {
        if (holdTimer != null) holdTimer.cancel();
        holdSecondsLeft = HOLD_SECONDS;

        holdTimer = new CountDownTimer(HOLD_SECONDS * 1000L, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                holdSecondsLeft = (int) (millisUntilFinished / 1000) + 1;
                tvCountdown.setText(String.valueOf(holdSecondsLeft));
            }
            @Override
            public void onFinish() {
                stopVibration();
                showStageType();
            }
        }.start();
    }

    private void resetHoldTimer() {
        if (holdTimer != null) {
            holdTimer.cancel();
            holdTimer = null;
        }
        holdSecondsLeft = HOLD_SECONDS;
        tvCountdown.setText(String.valueOf(HOLD_SECONDS));
    }

    // ── Stage 2: Type the statement ───────────────────────────────────────────

    private void showStageType() {
        currentStage = STAGE_TYPE;

        tvTitle.setText("Type this exactly.");
        tvSubtitle.setText("\"" + REQUIRED_PHRASE + "\"");
        tvCountdown.setVisibility(View.GONE);
        etStatement.setVisibility(View.VISIBLE);
        etStatement.setText("");
        etStatement.setHint("Type the phrase above...");
        btnAction.setText("Confirm");
        btnAction.setEnabled(false);
        btnAction.setBackgroundColor(Color.DKGRAY);
        btnAction.setOnTouchListener(null);

        etStatement.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int i, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                boolean correct = s.toString().equals(REQUIRED_PHRASE);
                btnAction.setEnabled(correct);
                btnAction.setBackgroundColor(correct ? Color.WHITE : Color.DKGRAY);
            }
        });

        btnAction.setOnClickListener(v -> {
            if (etStatement.getText().toString().equals(REQUIRED_PHRASE)) {
                showStageCooldown();
            }
        });
    }

    // ── Stage 3: 15-second cooldown ───────────────────────────────────────────

    private void showStageCooldown() {
        currentStage = STAGE_COOLDOWN;

        tvTitle.setText("Go to work.");
        tvSubtitle.setText("Take a breath. The app opens in:");
        tvCountdown.setVisibility(View.VISIBLE);
        tvCountdown.setText(String.valueOf(COOLDOWN_SECONDS));
        etStatement.setVisibility(View.GONE);
        btnAction.setVisibility(View.GONE);

        cooldownTimer = new CountDownTimer(COOLDOWN_SECONDS * 1000L, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                tvCountdown.setText(String.valueOf((int)(millisUntilFinished / 1000) + 1));
            }
            @Override
            public void onFinish() {
                // Cooldown done — close overlay, blocked app is now accessible
                finish();
            }
        }.start();
    }

    // ── Vibration helpers ─────────────────────────────────────────────────────

    private void startVibration() {
        if (vibrator == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            long[] pattern = {0, 400, 100};
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
        } else {
            long[] pattern = {0, 400, 100};
            vibrator.vibrate(pattern, 0);
        }
    }

    private void stopVibration() {
        if (vibrator != null) vibrator.cancel();
    }

    // ── Lifecycle cleanup ─────────────────────────────────────────────────────

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (holdTimer != null)    holdTimer.cancel();
        if (cooldownTimer != null) cooldownTimer.cancel();
        stopVibration();
    }

    // Block back button during gauntlet
    @Override
    public void onBackPressed() {
        // Do nothing — user cannot back out
    }
}