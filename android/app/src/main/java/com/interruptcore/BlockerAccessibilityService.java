package com.interruptcore;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.Set;

public class BlockerAccessibilityService extends AccessibilityService {

    // SharedPreferences keys — JS side writes these, Java side reads them
    public static final String PREFS_NAME       = "InterruptSession";
    public static final String KEY_ACTIVE       = "sessionActive";
    public static final String KEY_BLOCKED_APPS = "blockedApps";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // We only care about window changes (app coming to foreground)
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;

        // Is there an active session?
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean sessionActive = prefs.getBoolean(KEY_ACTIVE, false);
        if (!sessionActive) return;

        // Get the package name of the app that just came to foreground
        CharSequence pkg = event.getPackageName();
        if (pkg == null) return;
        String packageName = pkg.toString();

        // Is this package in the blocked list?
        Set<String> blockedApps = prefs.getStringSet(KEY_BLOCKED_APPS, new HashSet<>());
        if (!blockedApps.contains(packageName)) return;

        // Block it — launch the gauntlet overlay
        Intent intent = new Intent(this, OverlayActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("blockedPackage", packageName);
        startActivity(intent);
    }

    @Override
    public void onInterrupt() {
        // Required override — nothing to do here
    }
}