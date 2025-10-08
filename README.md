# Battery Alarm

## DISCLAIMER: This App is 100% vibe coded, including this readme

A simple, privacy-focused Android app that triggers customizable alarms when your battery reaches specific charge levels.

## Features

### 🔋 Smart Battery Monitoring
- Monitor battery level in real-time via background service
- Create unlimited battery alarms with custom thresholds (0-100%)
- Separate triggers for **charging** and **discharging**
- Automatic trigger reset when moving away from threshold
- Auto-dismiss depletion alarms when charging starts

### 🔔 Four Alert Types
1. **Notification** - Silent notification in notification shade
2. **Priority Notification** - Notification with sound and vibration (plays once)
3. **Alert** - High-priority alert with sound and vibration (plays once)
4. **Full Alarm** - Continuous alarm with:
   - Looping alarm sound
   - Continuous vibration
   - Full-screen activity that wakes and unlocks screen
   - Non-dismissible notification
   - Bypasses Do Not Disturb mode

### 🎨 User Interface
- Material Design 3 with full dark/light mode support
- Clean, intuitive alarm list with enable/disable toggles
- Swipe-to-delete and delete button with confirmation
- Smart default naming with duplicate prevention
- Editable battery percentage with synchronized slider
- Test notification button to preview alarm behavior

### 🔒 Privacy & Permissions
- **No internet permission** - Works completely offline
- **No analytics or tracking**
- **No ads**
- Guided permission setup on first launch
- Clear explanations for each required permission

### ✅ Reliability
- Foreground service ensures monitoring continues
- Survives device reboot (auto-starts on boot)
- Battery optimization exemption for uninterrupted operation
- Comprehensive unit tests (57 tests)

## Screenshots

### Main Screen
<!-- Add screenshot here: Alarm list view showing multiple alarms with different types -->

### Alarm Creator
<!-- Add screenshot here: Create/edit alarm screen with percentage slider and options -->

## Installation

### Requirements
- Android 7.0 (API 24) or higher
- Recommended: Android 13+ for best experience

### From Source
1. Clone the repository:
   ```bash
   git clone https://github.com/yourusername/BatteryAlarm.git
   ```

2. Open in Android Studio

3. Build and run:
   ```bash
   ./gradlew assembleDebug
   ```

### From Releases
Download the latest APK from the [Releases](https://github.com/yourusername/BatteryAlarm/releases) page.

## Usage

### Creating Your First Alarm

1. **Launch the app** - Grant permissions when prompted (notifications, battery optimization, full-screen intent)

2. **Tap the + button** to create a new alarm

3. **Configure your alarm:**
   - **Name**: Auto-generated (e.g., "Alarm 1") or enter custom name
   - **Battery Level**: Set percentage (0-100%) using slider or text input
   - **Trigger When**: Choose "Charging" or "Discharging"
   - **Alert Type**: Select notification level (Notification, Priority, Alert, or Full Alarm)

4. **Tap "Save Alarm"**

5. **Test it** (optional): Tap "Test Notification" to preview how the alarm will behave

### Testing Alarms

To test your alarms without waiting for actual battery changes:

**Using Android Studio Emulator:**
1. Open Extended Controls (three dots on emulator panel)
2. Navigate to Battery section
3. Adjust charge level slider
4. Change charger connection status

**Using ADB (physical device or emulator):**
```bash
# Set battery level to 80%
adb shell dumpsys battery set level 80

# Simulate charging
adb shell dumpsys battery set status 2

# Simulate discharging
adb shell dumpsys battery set status 3

# Reset to actual values
adb shell dumpsys battery reset
```

### Managing Alarms

- **Enable/Disable**: Use the toggle switch on each alarm
- **Edit**: Tap on an alarm to modify its settings
- **Delete**: Swipe left/right or tap the delete button, then confirm

### Dismissing Alarms

**For Notification/Priority/Alert:**
- Swipe away the notification OR
- Tap the notification to open the app

**For Full Alarm:**
- Tap "Dismiss" button on the full-screen activity OR
- Pull down notification shade → Tap "Dismiss" action button
- **Note**: Full alarm notifications cannot be swiped away until dismissed

## Permissions Explained

### Required Permissions

- **Notifications** (`POST_NOTIFICATIONS`, Android 13+)
  - Required to show battery alarm notifications

- **Foreground Service** (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`)
  - Required to monitor battery in the background

- **Boot Completed** (`RECEIVE_BOOT_COMPLETED`)
  - Required to restart monitoring after device reboot

- **Battery Optimization Exemption**
  - Ensures the app isn't killed by battery saver
  - Required for reliable background monitoring

### Full Alarm Only

- **Wake Lock** (`WAKE_LOCK`)
  - Turns screen on when alarm triggers

- **Vibrate** (`VIBRATE`)
  - Enables continuous vibration for full alarm

- **Full Screen Intent** (`USE_FULL_SCREEN_INTENT`, Android 14+)
  - Shows full-screen alarm activity on lock screen
  - Requires manual permission grant in Settings

- **Schedule Exact Alarm** (`SCHEDULE_EXACT_ALARM`)
  - Ensures precise alarm timing

## Technical Details

### Architecture
- **Language**: Kotlin
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 35 (Android 15)
- **Architecture**: MVVM with Repository pattern
- **Persistence**: SharedPreferences with JSON serialization
- **Testing**: JUnit + Mockito (57 unit tests)

### Key Components
- **BatteryMonitorService**: Foreground service monitoring battery via BroadcastReceiver
- **AlarmSoundService**: Background service for continuous alarm sound playback
- **TriggerRepository**: Data persistence layer with CRUD operations
- **PermissionHelper**: Utility for permission checks and requests
- **PermissionSetupDialog**: Guided first-launch permission setup

### Dependencies
All dependencies are **Apache 2.0 licensed** (AndroidX, Material Design, Kotlin):
- No proprietary libraries
- No third-party SDKs
- No analytics or tracking
- No binary blobs

### Privacy
- **100% offline** - No internet permission
- **No data collection** - Nothing is sent anywhere
- **Local storage only** - All data stays on your device
- **Open source** - Full transparency

## Building from Source

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17 or newer
- Android SDK Platform 35
- Android SDK Build-Tools 35.0.0

### Build Commands
```bash
# Debug build
./gradlew assembleDebug

# Release build (unsigned)
./gradlew assembleRelease

# Run unit tests
./gradlew test

# Install debug build to connected device
./gradlew installDebug
```

### Running Tests
```bash
# Run all unit tests
./gradlew test

# Run specific test class
./gradlew test --tests BatteryTriggerTest

# Generate test coverage report
./gradlew testDebugUnitTestCoverage
```

## License

This project is licensed under the **GNU General Public License v3.0** - see the [LICENSE](LICENSE) file for details.

### What this means:
- ✅ You can use this app freely
- ✅ You can modify the source code
- ✅ You can distribute modified versions
- ✅ You can use it commercially
- ⚠️ You must share your modifications under GPL-3.0
- ⚠️ You must include the original license and copyright notice
- ⚠️ No warranty provided

## Planned Features
- [ ] Snooze functionality
- [ ] Custom alarm sounds
- [ ] Alarm history/logs
- [ ] Battery usage statistics
- [ ] Export/import alarm configurations


