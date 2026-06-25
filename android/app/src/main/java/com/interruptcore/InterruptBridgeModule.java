package com.interruptcore;

import android.content.SharedPreferences;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.os.Build;

import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.ReadableArray;

import java.util.HashSet;
import java.util.Set;

public class InterruptBridgeModule extends ReactContextBaseJavaModule {

    private final ReactApplicationContext reactContext;

    public InterruptBridgeModule(ReactApplicationContext context) {
        super(context);
        this.reactContext = context;
    }

    // Name JS uses to call this module: NativeModules.InterruptBridge
    @Override
    public String getName() {
        return "InterruptBridge";
    }

    // Called from JS when user presses "Lock Session"
    // Writes session data to SharedPreferences so the
    // AccessibilityService can read it (services have no JS access)
    @ReactMethod
    public void startSession(ReadableArray blockedPackages) {
        SharedPreferences prefs = reactContext
            .getSharedPreferences(BlockerAccessibilityService.PREFS_NAME, 
                                  ReactApplicationContext.MODE_PRIVATE);

        Set<String> pkgSet = new HashSet<>();
        for (int i = 0; i < blockedPackages.size(); i++) {
            pkgSet.add(blockedPackages.getString(i));
        }

        prefs.edit()
            .putBoolean(BlockerAccessibilityService.KEY_ACTIVE, true)
            .putStringSet(BlockerAccessibilityService.KEY_BLOCKED_APPS, pkgSet)
            .apply();
    }

    // Called from JS when session ends (naturally or give up)
    @ReactMethod
    public void endSession() {
        SharedPreferences prefs = reactContext
            .getSharedPreferences(BlockerAccessibilityService.PREFS_NAME,
                                  ReactApplicationContext.MODE_PRIVATE);
        prefs.edit()
            .putBoolean(BlockerAccessibilityService.KEY_ACTIVE, false)
            .apply();
    }

    // Called from JS during the gauntlet hold phase
    // Vibrates continuously while user holds the button
    @ReactMethod
    public void startVibration() {
        Vibrator vibrator = (Vibrator) reactContext
            .getSystemService(ReactApplicationContext.VIBRATOR_SERVICE);
        if (vibrator == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Repeating pattern: 0ms delay, 500ms on, repeat from index 0
            long[] pattern = {0, 500};
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
        } else {
            long[] pattern = {0, 500};
            vibrator.vibrate(pattern, 0);
        }
    }

    // Called from JS when hold is released or gauntlet ends
    @ReactMethod
    public void stopVibration() {
        Vibrator vibrator = (Vibrator) reactContext
            .getSystemService(ReactApplicationContext.VIBRATOR_SERVICE);
        if (vibrator != null) vibrator.cancel();
    }

    // Check if our Accessibility Service is enabled
@ReactMethod
public void isAccessibilityEnabled(com.facebook.react.bridge.Promise promise) {
    try {
        android.provider.Settings.Secure.getString(
            reactContext.getContentResolver(),
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        
        String enabledServices = android.provider.Settings.Secure.getString(
            reactContext.getContentResolver(),
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        
        boolean enabled = enabledServices != null &&
            enabledServices.contains(
                reactContext.getPackageName() + "/" +
                reactContext.getPackageName() + ".BlockerAccessibilityService"
            );
            
        promise.resolve(enabled);
    } catch (Exception e) {
        promise.resolve(false);
    }
}

// Check if overlay permission is granted
@ReactMethod
public void isOverlayPermissionGranted(com.facebook.react.bridge.Promise promise) {
    try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            promise.resolve(android.provider.Settings.canDrawOverlays(reactContext));
        } else {
            promise.resolve(true);
        }
    } catch (Exception e) {
        promise.resolve(false);
    }
}
}