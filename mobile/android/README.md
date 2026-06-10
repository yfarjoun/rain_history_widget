# Android (Glance)

Target: Android 13+ (API 33), or 12+ if you want Material You theming.
Kotlin + Jetpack Compose for the app, Glance for the widget.

## Project structure (after you create the Android Studio project)

```
app/
├── src/main/java/com/<yourdomain>/rainhistory/
│   ├── MainActivity.kt
│   ├── ui/
│   │   ├── LocationsScreen.kt
│   │   ├── SearchScreen.kt
│   │   └── WindowPicker.kt
│   ├── data/
│   │   ├── OpenMeteo.kt        — drop in from snippets/
│   │   ├── Config.kt
│   │   └── SharedStore.kt
│   └── widget/
│       ├── RainWidget.kt       — Glance composable
│       ├── RainWidgetReceiver.kt
│       └── RefreshWorker.kt
└── src/main/res/
    └── xml/
        └── rain_widget_info.xml
```

## Setup checklist

1. **Google Play Console** — $25 one-time. Create a developer account.
2. **New Android Studio project**:
   - Template: Empty Compose Activity.
   - Min SDK: 33 (or 31 if you want broader reach without Material You).
   - Package: `com.<yourdomain>.rainhistory`.
3. **Add Glance dependency** to `app/build.gradle`:
   ```kotlin
   implementation("androidx.glance:glance-appwidget:1.1.0")
   implementation("androidx.glance:glance-material3:1.1.0")
   implementation("androidx.work:work-runtime-ktx:2.9.0")
   implementation("androidx.datastore:datastore-preferences:1.1.1")
   implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
   ```
4. **Manifest** — declare the widget receiver:
   ```xml
   <receiver
       android:name=".widget.RainWidgetReceiver"
       android:exported="true">
       <intent-filter>
           <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
       </intent-filter>
       <meta-data
           android:name="android.appwidget.provider"
           android:resource="@xml/rain_widget_info" />
   </receiver>
   ```
5. **`res/xml/rain_widget_info.xml`** — widget size, refresh, preview.

## Storage

```kotlin
val Context.dataStore by preferencesDataStore(name = "rain_widget")
val CONFIG_KEY = stringPreferencesKey("rain-widget-config-v1")
```

Both the app and the widget composable can read/write through the same
`Context.dataStore`. Use `kotlinx.serialization` to round-trip the
`Config` data class.

## Refresh

```kotlin
val refresh = PeriodicWorkRequestBuilder<RefreshWorker>(6, TimeUnit.HOURS)
    .build()
WorkManager.getInstance(context).enqueueUniquePeriodicWork(
    "rain-widget-refresh",
    ExistingPeriodicWorkPolicy.KEEP,
    refresh
)
```

In `RefreshWorker.doWork`, call `OpenMeteo.fetchAll` and update the
DataStore; then trigger a widget update:

```kotlin
RainWidget().updateAll(applicationContext)
```

On user-driven config changes in the app, also call
`RainWidget().updateAll(context)` after writing the new config.

## Play Console listing

- **Privacy policy URL** — required. Host a static page off your GitHub
  repo (`https://<you>.github.io/rain_history_widget/privacy.html`).
- **Data safety** form — data collected: none. Data shared: none. The
  only network call is to `api.open-meteo.com`, declare under
  "Approximate location accessed without device permission".
- **Screenshots** — 2 to 8 at any of: 1080×1920, 1440×2560.
- **Feature graphic** — 1024×500 PNG. Required for the store entry.
- **Content rating** — IARC questionnaire; rain widget = "Everyone".

## Testing on device

- Run on a physical device or AVD (Pixel 6+ for Material You).
- Add the widget: long-press home → Widgets → Rain History.
- Force refresh: in the app's debug menu (add one for v1), call
  `RainWidget().updateAll(context)`.
