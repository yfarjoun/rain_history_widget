# iOS (WidgetKit)

Target: iOS 17+. SwiftUI for both the app and the widget.

## Project structure (after you create the Xcode project)

```
RainHistory.xcodeproj
├── RainHistory/                — App target
│   ├── RainHistoryApp.swift
│   ├── LocationsView.swift
│   ├── SearchView.swift
│   ├── WindowPicker.swift
│   └── Shared/
│       ├── OpenMeteo.swift     — drop in from snippets/
│       ├── Config.swift
│       └── SharedStore.swift
└── RainWidget/                 — Widget Extension target
    ├── RainWidget.swift
    ├── Provider.swift
    └── Shared/                 — symlink or copy of ../RainHistory/Shared
```

## Setup checklist

1. **Apple Developer Program** — $99/yr. Sign in to Xcode with the
   developer-enabled Apple ID.
2. **New Xcode project**, iOS App template, SwiftUI lifecycle.
   - Bundle identifier: `com.<yourdomain>.rainhistory` (must be unique).
3. **Add Widget Extension target**: File → New → Target → Widget Extension.
   - Uncheck "Include Configuration Intent" for v1 (add it in v1.1).
4. **App Group entitlement** on **both** targets:
   - Capabilities → App Groups → add `group.com.<yourdomain>.rainhistory`.
   - The widget reads the shared config from this group; the app writes.
5. **Drop `snippets/OpenMeteo.swift`** into `RainHistory/Shared/`.
   Add to *both* targets' membership.
6. **Networking entitlement**: nothing special needed — the apps just
   need ATS-compliant HTTPS, which Open-Meteo provides.

## Storage

```swift
let suite = UserDefaults(suiteName: "group.com.<yourdomain>.rainhistory")!
suite.set(jsonData, forKey: "rain-widget-config-v1")
```

Both the app and the widget extension can read/write through this
suite. JSON encoding the `Config` struct keeps the format identical to
what the macOS widget writes to `localStorage`.

## Refresh

In the widget's `TimelineProvider`:

```swift
func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
    Task {
        let config = SharedStore.load()
        let entries = try? await OpenMeteo.fetchAll(config: config)
        let next = Date().addingTimeInterval(6 * 60 * 60)   // 6h
        completion(Timeline(entries: [Entry(date: Date(), data: entries ?? [])],
                            policy: .after(next)))
    }
}
```

On state changes in the app:

```swift
WidgetCenter.shared.reloadAllTimelines()
```

## Privacy disclosures (App Store Connect)

- **Data Linked to You**: none.
- **Data Not Linked to You**: none.
- **Tracking**: none.
- **Third-party domains contacted**: list `api.open-meteo.com` and
  `geocoding-api.open-meteo.com` in the app description; Apple doesn't
  require this in the privacy form but reviewers occasionally ask.

## Testing on device

- Build for physical device (the widget renderer is much closer to
  reality than the simulator's widget gallery).
- Add the widget from long-press → Edit Home Screen → "+" → search
  "Rain History".
- Force a refresh from Xcode: Debug → Reload Widget Timelines.

## Submission notes

- Screenshots required: 6.7" (iPhone 15 Pro Max), 6.5" (older Pro Max),
  5.5" (legacy). One of each is the minimum.
- App Privacy questionnaire: see above.
- Encryption declaration: "No, my app does not use non-exempt
  encryption" (HTTPS only).
