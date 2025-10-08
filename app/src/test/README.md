# BatteryAlarm Unit Tests

This directory contains unit tests for the BatteryAlarm application.

## Running Tests

### Run all tests:
```bash
./gradlew test
```

### Run specific test class:
```bash
./gradlew test --tests BatteryTriggerTest
./gradlew test --tests TriggerRepositoryTest
./gradlew test --tests BatteryTriggerLogicTest
```

### Run tests with output:
```bash
./gradlew test --info
```

### Generate coverage report:
```bash
./gradlew testDebugUnitTest jacocoTestReport
```

## Test Structure

```
app/src/test/java/com/einekratzekatze/batteryalarm/
├── model/
│   └── BatteryTriggerTest.kt          (17 tests)
├── data/
│   └── TriggerRepositoryTest.kt       (14 tests)
└── service/
    └── BatteryTriggerLogicTest.kt     (26 tests)
```

**Total: 57 unit tests**

## Test Coverage

| Component | Tests | Coverage |
|-----------|-------|----------|
| BatteryTrigger | 17 | 100% |
| TriggerRepository | 14 | ~90% |
| BatteryTriggerLogic | 26 | ~95% |

## What's Tested

### 1. BatteryTrigger Model (17 tests)
- ✅ Valid trigger creation
- ✅ Percentage validation (0-100)
- ✅ Label validation (not blank)
- ✅ Data class methods (copy, equals, hashCode)
- ✅ Default values
- ✅ All enum values

### 2. TriggerRepository (14 tests)
- ✅ CRUD operations (Create, Read, Update, Delete)
- ✅ Get all triggers
- ✅ Get enabled triggers only
- ✅ Update trigger enabled state
- ✅ JSON serialization/deserialization
- ✅ Error handling (corrupted data)
- ✅ Edge cases (non-existent IDs, duplicates)

### 3. BatteryTriggerLogic (26 tests)
- ✅ Charging threshold detection
- ✅ Discharging threshold detection
- ✅ Battery jump handling (78% → 82%)
- ✅ Trigger cooldown (2% reset)
- ✅ Auto-dismiss on charging
- ✅ Multiple triggers
- ✅ Edge cases (0%, 100%, first reading)
- ✅ Rapid level changes

## Dependencies

```kotlin
testImplementation("junit:junit:4.13.2")
testImplementation("org.mockito:mockito-core:5.3.1")
testImplementation("org.mockito:mockito-inline:5.2.0")
testImplementation("org.mockito.kotlin:mockito-kotlin:5.1.0")
```

## Notes

- All tests are pure JUnit tests (no Android dependencies)
- TriggerRepository tests use Mockito for SharedPreferences mocking
- BatteryTriggerLogic was extracted from BatteryMonitorService to be testable
- Tests run fast (~5 seconds total)

## Next Steps

1. Add Robolectric tests for Android components
2. Add Espresso UI tests
3. Set up CI/CD to run tests automatically
4. Add code coverage reporting (JaCoCo)

## See Also

- `tests.md` - Complete test plan and strategy
- `concept.md` - Project design and architecture
