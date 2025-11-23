# CLAUDE.md - Battery Alarm Project Guide

## Project Overview

Battery Alarm is a privacy-focused Android application that triggers customizable alarms when the battery reaches specific charge levels. The app monitors battery levels via a foreground service and supports four alert types (Notification, Priority Notification, Alert, Full Alarm).

**Key characteristics:**
- 100% offline (no internet permission)
- No analytics, tracking, or ads
- GPL-3.0 licensed
- Min SDK 24 (Android 7.0), Target SDK 35 (Android 15)

## Build Commands

```bash
# Debug build
./gradlew assembleDebug

# Release build (requires keystore.properties)
./gradlew assembleRelease

# Run all unit tests
./gradlew test

# Run specific test class
./gradlew test --tests BatteryTriggerTest

# Install debug build to connected device
./gradlew installDebug

# Clean build
./gradlew clean
```

## Project Structure

```
BatteryAlarm/
├── app/
│   ├── build.gradle.kts          # App-level build config
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/einekratzekatze/batteryalarm/
│       │   │   ├── MainActivity.kt           # Main alarm list screen
│       │   │   ├── AlarmCreatorActivity.kt   # Create/edit alarm UI
│       │   │   ├── FullScreenAlarmActivity.kt# Full-screen alarm display
│       │   │   ├── FirstFragment.kt          # Alarm list fragment
│       │   │   ├── model/                    # Data models
│       │   │   │   ├── BatteryTrigger.kt     # Core alarm data class
│       │   │   │   ├── ActionType.kt         # Alert type enum
│       │   │   │   └── Direction.kt          # Charging/Discharging enum
│       │   │   ├── data/
│       │   │   │   └── TriggerRepository.kt  # SharedPrefs persistence
│       │   │   ├── service/
│       │   │   │   ├── BatteryMonitorService.kt  # Foreground battery monitor
│       │   │   │   ├── BatteryTriggerLogic.kt    # Trigger evaluation logic
│       │   │   │   └── AlarmSoundService.kt      # Continuous alarm playback
│       │   │   ├── receiver/
│       │   │   │   ├── BootReceiver.kt       # Auto-start on boot
│       │   │   │   └── AlarmDismissReceiver.kt
│       │   │   ├── ui/
│       │   │   │   ├── TriggerAdapter.kt     # RecyclerView adapter
│       │   │   │   └── PermissionSetupDialog.kt
│       │   │   └── util/
│       │   │       └── PermissionHelper.kt   # Permission utilities
│       │   └── res/                          # Resources (layouts, strings, etc.)
│       ├── test/                             # Unit tests (JUnit + Mockito)
│       └── androidTest/                      # Instrumented tests
├── gradle/
│   └── libs.versions.toml        # Version catalog
├── build.gradle.kts              # Root build config
├── settings.gradle.kts           # Project settings
└── gradlew / gradlew.bat         # Gradle wrapper
```

## Architecture

### Pattern: MVVM with Repository
- **Model**: `BatteryTrigger` data class with validation in `init` block
- **Repository**: `TriggerRepository` handles SharedPreferences persistence with JSON serialization
- **Service Layer**: `BatteryMonitorService` (foreground) monitors battery via BroadcastReceiver

### Key Components

| Component | Purpose |
|-----------|---------|
| `BatteryTrigger` | Core data model with percentage (0-100), direction, actionType, label |
| `TriggerRepository` | CRUD operations using SharedPreferences + JSON |
| `BatteryMonitorService` | Foreground service monitoring `ACTION_BATTERY_CHANGED` |
| `AlarmSoundService` | Background service for looping alarm sounds |
| `PermissionHelper` | Utility for runtime permission checks/requests |

### Data Flow
1. User creates alarm in `AlarmCreatorActivity`
2. Alarm saved via `TriggerRepository` to SharedPreferences
3. `BatteryMonitorService` receives battery broadcasts
4. Service checks enabled triggers against current/previous levels
5. Matching triggers fire notifications/alarms via `NotificationManager`

## Domain Models

### BatteryTrigger
```kotlin
data class BatteryTrigger(
    val id: String = UUID.randomUUID().toString(),
    val percentage: Int,        // 0-100, validated
    val direction: Direction,   // CHARGING or DISCHARGING
    val actionType: ActionType, // Alert severity level
    val isEnabled: Boolean = true,
    val label: String           // Non-blank, validated
)
```

### ActionType (Alert Levels)
- `NOTIFICATION` - Silent notification
- `PRIORITY_NOTIFICATION` - Notification with sound/vibration (once)
- `ALERT` - High-priority alert (once)
- `FULL_ALARM` - Continuous looping alarm with full-screen activity

### Direction
- `CHARGING` - Trigger when battery charges up to threshold
- `DISCHARGING` - Trigger when battery depletes to threshold

## Code Conventions

### Kotlin Style
- Data classes for models with validation in `init` blocks
- Extension functions for JSON serialization (e.g., `BatteryTrigger.toJson()`)
- Companion objects for constants and static utilities
- `@Test` annotations with backtick names for readable test descriptions

### File Headers
All source files include GPL-3.0 license header:
```kotlin
/*
 * Battery Alarm - Battery level monitoring and notification app for Android
 * Copyright (C) 2025  Theodor (einekratzekatze)
 * ...GPL-3.0 notice...
 */
```

### Android Conventions
- ViewBinding enabled (`buildFeatures { viewBinding = true }`)
- Notification channels created in service `onCreate()`
- PendingIntents use `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`
- Foreground service type: `specialUse` for battery monitoring

## Testing

### Unit Tests (57 tests)
Located in `app/src/test/java/com/einekratzekatze/batteryalarm/`

- `BatteryTriggerTest` - Model validation tests
- `TriggerRepositoryTest` - Repository CRUD tests (mocked SharedPreferences)
- `BatteryTriggerLogicTest` - Trigger evaluation logic tests

### Test Style
```kotlin
@Test
fun `descriptive test name with backticks`() {
    // Given
    val trigger = BatteryTrigger(...)

    // When/Then
    assertEquals(expected, actual)
}

@Test(expected = IllegalArgumentException::class)
fun `throw exception when condition fails`() { ... }
```

### Running Tests
```bash
./gradlew test                              # All unit tests
./gradlew test --tests BatteryTriggerTest   # Single class
./gradlew testDebugUnitTest                 # Debug variant only
```

## Permissions

Required permissions in AndroidManifest.xml:
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` - Background monitoring
- `POST_NOTIFICATIONS` - Show notifications (Android 13+)
- `RECEIVE_BOOT_COMPLETED` - Auto-start on boot
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` - Avoid being killed
- `WAKE_LOCK` - Turn screen on for alarms
- `USE_FULL_SCREEN_INTENT` - Full-screen alarm activity
- `SCHEDULE_EXACT_ALARM` - Precise alarm timing
- `VIBRATE` - Alarm vibration

## Dependencies

All AndroidX and Material Design (Apache 2.0 licensed):
- `androidx.core:core-ktx`
- `androidx.appcompat:appcompat`
- `com.google.android.material:material`
- `androidx.constraintlayout:constraintlayout`
- `androidx.navigation:navigation-fragment-ktx`
- `androidx.navigation:navigation-ui-ktx`

Testing:
- JUnit 4.13.2
- Mockito 5.3.1 / mockito-inline / mockito-kotlin

## Important Notes for AI Assistants

1. **Privacy First**: Never add internet permissions, analytics, or tracking
2. **License Compliance**: Maintain GPL-3.0 headers on all source files
3. **Validation**: `BatteryTrigger` validates percentage (0-100) and label (non-blank) in `init`
4. **Trigger Reset**: Triggers reset when battery moves 2% away from threshold
5. **Auto-dismiss**: Depletion triggers clear when charging starts
6. **Persistence**: Data stored in SharedPreferences as JSON arrays
7. **No Room/SQLite**: Intentionally uses simple SharedPreferences for minimal footprint

## Development Tips

### Testing Battery Levels
```bash
# Set battery level
adb shell dumpsys battery set level 80

# Simulate charging
adb shell dumpsys battery set status 2

# Simulate discharging
adb shell dumpsys battery set status 3

# Reset to actual values
adb shell dumpsys battery reset
```

### Notification Channels
- `battery_service` - Low importance, persistent service notification
- `battery_normal` - Default, standard notifications
- `battery_alarm` - High priority, alerts with sound
- `battery_full_alarm` - High priority, bypasses DND, full-screen intent
