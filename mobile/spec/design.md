# Widget design spec

Visual and interaction spec for the iOS WidgetKit + Android Glance
widgets. Derived from the macOS `rain.jsx` so the three clients look
related.

## Sizes

- **iOS**: support `systemSmall` and `systemMedium`. Skip Large and
  Lock-screen variants for v1.
- **Android**: target a `200dp × 110dp` cell minimum, allow stretch up
  to `300dp × 160dp`.

### What fits in each size

| Size | Locations shown | Window picker | Notes |
|------|-----------------|---------------|-------|
| Small (~150×150) | 1 | hidden | tap to open app |
| Medium (~330×150) | up to 3 | visible | full layout |
| Large | n/a | n/a | not in v1 |

## Layout (Medium)

```
┌─────────────────────────────────────────┐
│ ☔ PRECIPITATION · LAST 14D         ⚙   │
│                                          │
│ Sainte-Lucie                  45 mm     │
│                            −20 mm net   │
│ Montréal                      52 mm     │
│                             +8 mm net   │
│ ─────────────────────────────────────── │
│  1d    7d   [14d]   30d   90d           │
└─────────────────────────────────────────┘
```

- Card has rounded corners (radius 14pt/dp), a translucent dark
  background, and a subtle 1pt border.
- The gear is decorative on the widget itself (widgets don't have
  inline action targets beyond the whole-widget tap on iOS); tapping
  anywhere opens the app.

## Layout (Small)

```
┌──────────────────┐
│ ☔  LAST 14D     │
│                  │
│ Sainte-Lucie     │
│        45 mm     │
│     −20 mm net   │
└──────────────────┘
```

- Single primary location.
- Window label is read-only; change it in the app.

## Typography

| Role | iOS | Android |
|------|-----|---------|
| Section label ("PRECIPITATION · LAST 14D") | SF Pro, 11pt, semibold, uppercase, +0.07em tracking | Roboto, 11sp, medium, uppercase, letter-spacing 0.7sp |
| Location name | SF Pro, 13pt, regular | Roboto, 13sp, regular |
| Rain headline number | SF Pro Rounded, 22pt, medium, tabular | Roboto, 22sp, medium, tabular |
| Rain unit ("mm") | SF Pro, 11pt, regular, 55% opacity | Roboto, 11sp, regular, 55% alpha |
| Net subline | SF Pro, 10.5pt, regular, tabular | Roboto, 10.5sp, regular, tabular |
| Window button | SF Pro, 11pt, medium | Roboto, 11sp, medium |

## Colors

All colors expressed in widget light mode; widgets follow the system
appearance, so define both light and dark variants.

| Token | Light | Dark | Use |
|-------|-------|------|-----|
| `card.bg` | rgba(255,255,255,0.62) | rgba(22,24,30,0.62) | card background |
| `card.border` | rgba(0,0,0,0.08) | rgba(255,255,255,0.08) | 1pt outline |
| `text.primary` | #1a1a1a | #ffffff | location names, headlines |
| `text.secondary` | rgba(0,0,0,0.55) | rgba(255,255,255,0.55) | units, captions |
| `text.tertiary` | rgba(0,0,0,0.45) | rgba(255,255,255,0.45) | labels |
| `net.deficit` | #c8501a | #ffb085 | negative net (drying) |
| `net.surplus` | #2c8a2c | #a7d8a7 | positive net (gaining) |
| `accent.error` | #b03030 | #ff8a8a | error states |

### Background blur

The macOS widget uses CSS `backdrop-filter: blur(24px) saturate(140%)`.
On iOS, `Material` or `.regularMaterial` background does the same. On
Android, Glance doesn't support live blur — use the flat translucent
color and let it ride on whatever wallpaper is behind.

## Interactions

### Widget surface
- Whole-widget tap → opens the app.
- iOS 17+: `AppIntentConfiguration` can let users pick which location
  is the "primary" for a small widget. v1.1.

### App screen
- **Locations list** — each row shows name, lat/lon coords, and a
  trailing delete button. Disable delete when only one location
  remains.
- **Add location** — tap "+" → modal with a search field that hits the
  geocoding API after 300ms debounce. Tap a result to add.
- **Window picker** — segmented control with the same 1d/7d/14d/30d/90d
  options as the macOS widget. Current selection persists.
- **About / settings** — small bottom section: app version, link to
  privacy policy, "Made with ❤" attribution.

## Persistence

Single key in shared storage (App Group on iOS, DataStore on Android),
JSON-encoded:

```json
{
  "locations": [
    {"id": "sainte-lucie", "name": "Sainte-Lucie", "lat": 46.13, "lon": -74.30, "tz": "America/Montreal"}
  ],
  "windowDays": 14
}
```

(No position field — mobile widgets are positioned by the OS, not
draggable inside their cells.)

The shared storage key is read by the widget on each refresh and
written by the app on every change.
