# BatteryAlarm

## Publishing

- [ ] Add GitHub release tags (prerequisite for F-Droid)
- [ ] Publish on Stores
    - [ ] **Google Play**
        - Create/use Developer account ($25 one-time fee)
        - Generate signed release AAB with a keystore (keep keystore safe permanently)
        - Prepare store listing: 512px icon, 1024x500 feature graphic, ≥2 screenshots, short + full description
        - Complete content rating questionnaire
        - Fill out data safety form (no data collected → straightforward)
        - Declare `FOREGROUND_SERVICE_SPECIAL_USE` — written justification required, manual review by Google (can take days/weeks)
        - Declare `USE_FULL_SCREEN_INTENT` (Android 14+ policy requirement)
        - Justify `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` ("app must run reliably to sound alarms")
    - [ ] **Accrescent**
        - Privacy-focused, signed-package store; check accrescent.app for submission process
        - Requires signed APK and reproducible build metadata
    - [ ] **F-Droid**
        - Fork `https://gitlab.com/fdroid/fdroiddata`
        - Add `metadata/com.einekratzekatze.batteryalarm.yml` with build recipe pointing to GitHub tags
        - Submit merge request; F-Droid builds from source automatically
        - No binary submission needed — they verify and build it themselves
        - Prerequisite: GitHub release tags must exist

## Notifications

- [x] **Auto-dismiss alarm/notification on charge state change**
    - When a DISCHARGING trigger fires (low battery warning) and the user then plugs in the charger → automatically stop the alarm and cancel the notification
    - When a CHARGING trigger fires (high battery warning) and the user then unplugs the charger → automatically stop the alarm and cancel the notification
    - Logic lives in `BatteryMonitorService.onBatteryChanged()`: detect the `isCharging` flip, then broadcast `ACTION_STOP_ALARM` to `AlarmSoundService` and cancel the trigger notification by ID
    - Currently `firedTriggers.clear()` is called on charge state change but the active alarm/notification is not stopped

- [x] **Fix alarm notification vanishing while alarm is still ringing**
    - Root cause: alarm notification is posted by `BatteryMonitorService` but sound runs in `AlarmSoundService`; if the monitor service updates or cancels that notification ID, the UI disappears while audio continues
    - Fix: move alarm notification ownership into `AlarmSoundService` — post it as that service's own foreground notification so it lives and dies with the sound
    - Reference: Android Clock keeps its alarm notification alive this way

- [x] **Update battery percentage live in service notification**
    - Pass current `batteryPct` into `createServiceNotification()` and call `notificationManager.notify()` on each `onBatteryChanged()` tick
    - Trivial change; no architectural impact
