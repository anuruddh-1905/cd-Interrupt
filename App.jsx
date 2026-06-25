import React, { useState, useEffect, useCallback } from 'react';
import {
  StyleSheet,
  Text,
  View,
  TouchableOpacity,
  Switch,
  StatusBar,
  SafeAreaView,
  FlatList,
  NativeModules,
  TextInput,
  Modal,
  Linking,
} from 'react-native';

const { InterruptBridge } = NativeModules;

// ─── App Catalogue ────────────────────────────────────────────────────────────

const TARGET_APPS = [
  { id: '1', name: 'Instagram',   packageName: 'com.instagram.android' },
  { id: '2', name: 'WhatsApp',    packageName: 'com.whatsapp' },
  { id: '3', name: 'YouTube',     packageName: 'com.google.android.youtube' },
  { id: '4', name: 'Twitter / X', packageName: 'com.twitter.android' },
  { id: '5', name: 'LinkedIn',    packageName: 'com.linkedin.android' },
  { id: '6', name: 'Reddit',      packageName: 'com.reddit.frontpage' },
  { id: '7', name: 'TikTok',      packageName: 'com.zhiliaoapp.musically' },
  { id: '8', name: 'Snapchat',    packageName: 'com.snapchat.android' },
];

// ─── Permission Modal ─────────────────────────────────────────────────────────
// Shown when user tries to toggle an app without accessibility permission.
// 'type' is either 'accessibility' or 'overlay' — drives the copy.

function PermissionModal({ visible, type, onEnable, onDismiss }) {
  const isAccessibility = type === 'accessibility';

  const title = isAccessibility
    ? 'Accessibility permission needed'
    : 'Overlay permission needed';

  const body = isAccessibility
    ? 'To block apps, Interrupt needs Accessibility access. This lets it detect when a blocked app opens and show the lock screen on top of it.'
    : 'To show the lock screen over other apps, Interrupt needs the "Display over other apps" permission.';

  const settingsHint = isAccessibility
    ? 'Settings → Accessibility → Installed apps → Interrupt'
    : 'Settings → Apps → Interrupt → Display over other apps';

  return (
    <Modal
      visible={visible}
      transparent={true}
      animationType="fade"
      onRequestClose={onDismiss}
    >
      <View style={modal.backdrop}>
        <View style={modal.card}>

          <Text style={modal.title}>{title}</Text>
          <Text style={modal.body}>{body}</Text>
          <Text style={modal.hint}>{settingsHint}</Text>

          <View style={modal.actions}>
            <TouchableOpacity
              style={modal.dismissButton}
              onPress={onDismiss}
              activeOpacity={0.7}
            >
              <Text style={modal.dismissText}>Not now</Text>
            </TouchableOpacity>

            <TouchableOpacity
              style={modal.enableButton}
              onPress={onEnable}
              activeOpacity={0.85}
            >
              <Text style={modal.enableText}>Enable</Text>
            </TouchableOpacity>
          </View>

        </View>
      </View>
    </Modal>
  );
}

// ─── Main App ─────────────────────────────────────────────────────────────────

export default function App() {
  const [selectedApps,  setSelectedApps]  = useState([]);
  const [isTimerActive, setIsTimerActive] = useState(false);
  const [chosenHours,   setChosenHours]   = useState('00');
  const [chosenMinutes, setChosenMinutes] = useState('00');
  const [chosenSeconds, setChosenSeconds] = useState('00');
  const [secondsLeft,   setSecondsLeft]   = useState(0);

  // Permission modal state
  // null = hidden, 'accessibility' = show accessibility modal
  const [permissionModal, setPermissionModal] = useState(null);

  // ── Countdown tick ────────────────────────────────────────────────────────
  useEffect(() => {
    if (!isTimerActive || secondsLeft <= 0) return;
    const interval = setInterval(() => {
      setSecondsLeft((prev) => {
        if (prev <= 1) {
          setIsTimerActive(false);
          if (InterruptBridge) InterruptBridge.endSession();
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(interval);
  }, [isTimerActive, secondsLeft]);

  // ── Sync secondsLeft from inputs ──────────────────────────────────────────
  useEffect(() => {
    if (!isTimerActive) {
      const h = parseInt(chosenHours,   10) || 0;
      const m = parseInt(chosenMinutes, 10) || 0;
      const s = parseInt(chosenSeconds, 10) || 0;
      setSecondsLeft(h * 3600 + m * 60 + s);
    }
  }, [chosenHours, chosenMinutes, chosenSeconds, isTimerActive]);

  // ── Format countdown display ──────────────────────────────────────────────
  const formatTime = (total) => {
    const h = Math.floor(total / 3600);
    const m = Math.floor((total % 3600) / 60);
    const s = total % 60;
    return [h, m, s].map((n) => n.toString().padStart(2, '0')).join(':');
  };

  // ── Input handlers ────────────────────────────────────────────────────────
  const handleTextChange = (text, max, setFn) => {
    let cleaned = text.replace(/[^0-9]/g, '');
    if (cleaned !== '') {
      const num = parseInt(cleaned, 10);
      if (num > max) cleaned = max.toString();
    }
    setFn(cleaned);
  };

  const handleBlur = (value, setFn) => {
    const num = parseInt(value, 10) || 0;
    setFn(num.toString().padStart(2, '0'));
  };

  // ── Toggle app — checks accessibility permission first ────────────────────
  const toggleApp = useCallback(async (pkg) => {
    if (isTimerActive) return;

    const alreadyOn = selectedApps.includes(pkg);

    // Turning OFF never needs a permission check
    if (alreadyOn) {
      setSelectedApps((prev) => prev.filter((p) => p !== pkg));
      return;
    }

    // Turning ON — check accessibility permission first
    try {
      const enabled = InterruptBridge
        ? await InterruptBridge.isAccessibilityEnabled()
        : false;

      if (!enabled) {
        // Show modal instead of toggling
        setPermissionModal('accessibility');
        return;
      }
    } catch (e) {
      // If check fails, show modal to be safe
      setPermissionModal('accessibility');
      return;
    }

    // Permission is granted — toggle on
    setSelectedApps((prev) => [...prev, pkg]);
  }, [isTimerActive, selectedApps]);

  // ── Permission modal handlers ─────────────────────────────────────────────
  const handlePermissionEnable = () => {
    setPermissionModal(null);
    // Opens Accessibility settings directly
    Linking.openSettings();
  };

  const handlePermissionDismiss = () => {
    setPermissionModal(null);
    // Toggle stays off — nothing changes
  };

  // ── Session handlers ──────────────────────────────────────────────────────
  const handleLockSession = () => {
    if (selectedApps.length === 0 || secondsLeft === 0) return;
    if (InterruptBridge) InterruptBridge.startSession(selectedApps);
    setIsTimerActive(true);
  };

  const handleGiveUp = () => {
    if (InterruptBridge) InterruptBridge.endSession();
    setIsTimerActive(false);
    const h = parseInt(chosenHours,   10) || 0;
    const m = parseInt(chosenMinutes, 10) || 0;
    const s = parseInt(chosenSeconds, 10) || 0;
    setSecondsLeft(h * 3600 + m * 60 + s);
  };

  const canStart = selectedApps.length > 0 && secondsLeft > 0;

  // ─────────────────────────────────────────────────────────────────────────

  return (
    <SafeAreaView style={styles.container}>
      <StatusBar barStyle="light-content" backgroundColor="#000000" />

      {/* Permission Modal */}
      <PermissionModal
        visible={permissionModal !== null}
        type={permissionModal}
        onEnable={handlePermissionEnable}
        onDismiss={handlePermissionDismiss}
      />

      {/* Upper Half */}
      <View style={styles.upperHalf}>
        {isTimerActive ? (
          <View style={styles.countdownWrapper}>
            <Text style={styles.countdownText}>{formatTime(secondsLeft)}</Text>
            <Text style={styles.sessionLabel}>Session Guarded</Text>
          </View>
        ) : (
          <View style={styles.pickerWrapper}>
            <View style={styles.pickerRow}>

              <View style={styles.pickerColumn}>
                <TextInput
                  style={styles.timeInput}
                  keyboardType="number-pad"
                  maxLength={2}
                  value={chosenHours}
                  onChangeText={(t) => handleTextChange(t, 24, setChosenHours)}
                  onBlur={() => handleBlur(chosenHours, setChosenHours)}
                  selectTextOnFocus={true}
                />
                <Text style={styles.unitLabel}>h</Text>
              </View>

              <Text style={styles.colon}>:</Text>

              <View style={styles.pickerColumn}>
                <TextInput
                  style={styles.timeInput}
                  keyboardType="number-pad"
                  maxLength={2}
                  value={chosenMinutes}
                  onChangeText={(t) => handleTextChange(t, 59, setChosenMinutes)}
                  onBlur={() => handleBlur(chosenMinutes, setChosenMinutes)}
                  selectTextOnFocus={true}
                />
                <Text style={styles.unitLabel}>m</Text>
              </View>

              <Text style={styles.colon}>:</Text>

              <View style={styles.pickerColumn}>
                <TextInput
                  style={styles.timeInput}
                  keyboardType="number-pad"
                  maxLength={2}
                  value={chosenSeconds}
                  onChangeText={(t) => handleTextChange(t, 59, setChosenSeconds)}
                  onBlur={() => handleBlur(chosenSeconds, setChosenSeconds)}
                  selectTextOnFocus={true}
                />
                <Text style={styles.unitLabel}>s</Text>
              </View>

            </View>
          </View>
        )}
      </View>

      {/* Lower Half */}
      <View style={styles.lowerHalf}>
        <Text style={styles.sectionLabel}>Intercept Targets</Text>
        <FlatList
          data={TARGET_APPS}
          keyExtractor={(item) => item.id}
          showsVerticalScrollIndicator={false}
          contentContainerStyle={styles.listContent}
          renderItem={({ item }) => {
            const isOn = selectedApps.includes(item.packageName);
            return (
              <View style={[styles.appRow, isTimerActive && styles.appRowDisabled]}>
                <Text style={styles.appName}>{item.name}</Text>
                <Switch
                  trackColor={{ false: '#1A1A1A', true: '#FFFFFF' }}
                  thumbColor={isOn ? '#000000' : '#3A3A3A'}
                  ios_backgroundColor="#1A1A1A"
                  onValueChange={() => toggleApp(item.packageName)}
                  value={isOn}
                  disabled={isTimerActive}
                />
              </View>
            );
          }}
        />
      </View>

      {/* Footer */}
      <View style={styles.footer}>
        {isTimerActive ? (
          <TouchableOpacity style={styles.giveUpButton} onPress={handleGiveUp}>
            <Text style={styles.giveUpText}>Give Up (Triggers 60s Gauntlet)</Text>
          </TouchableOpacity>
        ) : (
          <TouchableOpacity
            style={[styles.lockButton, !canStart && styles.lockButtonDisabled]}
            disabled={!canStart}
            onPress={handleLockSession}
            activeOpacity={0.85}
          >
            <Text style={[styles.lockText, !canStart && styles.lockTextDisabled]}>
              {selectedApps.length === 0
                ? 'Select apps to block'
                : secondsLeft === 0
                ? 'Set a time above'
                : 'Lock Session'}
            </Text>
          </TouchableOpacity>
        )}
      </View>
    </SafeAreaView>
  );
}

// ─── Styles ───────────────────────────────────────────────────────────────────

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#000000',
  },
  upperHalf: {
    flex: 2,
    justifyContent: 'center',
    alignItems: 'center',
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: '#111111',
  },
  countdownWrapper: {
    alignItems: 'center',
  },
  countdownText: {
    fontSize: 64,
    fontWeight: '100',
    color: '#FFFFFF',
    letterSpacing: -1,
  },
  sessionLabel: {
    marginTop: 10,
    fontSize: 12,
    color: '#333333',
    fontWeight: '600',
    letterSpacing: 2,
    textTransform: 'uppercase',
  },
  pickerWrapper: {
    width: '100%',
    alignItems: 'center',
    justifyContent: 'center',
  },
  pickerRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    width: '100%',
  },
  pickerColumn: {
    width: '22%',
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
    backgroundColor: '#0F0F0F',
    borderRadius: 8,
    paddingVertical: 4,
  },
  timeInput: {
    color: '#FFFFFF',
    fontSize: 32,
    fontWeight: '300',
    textAlign: 'center',
    width: '100%',
    padding: 10,
  },
  unitLabel: {
    position: 'absolute',
    right: 6,
    bottom: 6,
    fontSize: 10,
    color: '#555555',
    fontWeight: '700',
  },
  colon: {
    color: '#2A2A2A',
    fontWeight: '200',
    fontSize: 32,
    marginHorizontal: 8,
  },
  lowerHalf: {
    flex: 3,
    paddingHorizontal: 24,
    paddingTop: 24,
  },
  sectionLabel: {
    color: '#3A3A3A',
    fontSize: 11,
    fontWeight: '700',
    textTransform: 'uppercase',
    letterSpacing: 1.5,
    marginBottom: 8,
  },
  listContent: {
    paddingBottom: 16,
  },
  appRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 15,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: '#161616',
  },
  appRowDisabled: {
    opacity: 0.35,
  },
  appName: {
    fontSize: 16,
    color: '#FFFFFF',
    fontWeight: '300',
    letterSpacing: 0.2,
  },
  footer: {
    paddingHorizontal: 24,
    paddingBottom: 32,
    paddingTop: 12,
  },
  lockButton: {
    backgroundColor: '#FFFFFF',
    paddingVertical: 17,
    borderRadius: 10,
    alignItems: 'center',
  },
  lockButtonDisabled: {
    backgroundColor: '#0F0F0F',
    borderWidth: StyleSheet.hairlineWidth,
    borderColor: '#1A1A1A',
  },
  lockText: {
    color: '#000000',
    fontSize: 14,
    fontWeight: '600',
    letterSpacing: 0.3,
  },
  lockTextDisabled: {
    color: '#333333',
  },
  giveUpButton: {
    backgroundColor: '#111111',
    paddingVertical: 17,
    borderRadius: 10,
    alignItems: 'center',
    borderWidth: StyleSheet.hairlineWidth,
    borderColor: '#2A2A2A',
  },
  giveUpText: {
    color: '#555555',
    fontSize: 14,
    fontWeight: '600',
    letterSpacing: 0.3,
  },
});

// ─── Modal Styles ─────────────────────────────────────────────────────────────

const modal = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.85)',
    justifyContent: 'center',
    alignItems: 'center',
    paddingHorizontal: 32,
  },
  card: {
    backgroundColor: '#0F0F0F',
    borderRadius: 14,
    borderWidth: StyleSheet.hairlineWidth,
    borderColor: '#222222',
    padding: 28,
    width: '100%',
  },
  title: {
    color: '#FFFFFF',
    fontSize: 17,
    fontWeight: '600',
    marginBottom: 12,
    letterSpacing: 0.1,
  },
  body: {
    color: '#888888',
    fontSize: 14,
    lineHeight: 21,
    fontWeight: '400',
    marginBottom: 12,
  },
  hint: {
    color: '#444444',
    fontSize: 11,
    fontWeight: '500',
    letterSpacing: 0.2,
    marginBottom: 28,
    fontStyle: 'italic',
  },
  actions: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
    gap: 12,
  },
  dismissButton: {
    paddingVertical: 10,
    paddingHorizontal: 18,
  },
  dismissText: {
    color: '#555555',
    fontSize: 14,
    fontWeight: '500',
  },
  enableButton: {
    backgroundColor: '#FFFFFF',
    paddingVertical: 10,
    paddingHorizontal: 20,
    borderRadius: 8,
  },
  enableText: {
    color: '#000000',
    fontSize: 14,
    fontWeight: '600',
  },
});