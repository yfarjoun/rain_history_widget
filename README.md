# rain_history_widget

An [Übersicht](https://tracesof.net/uebersicht/) widget that shows recent
precipitation totals — and the climatic water balance — for one or more
places on your macOS desktop, using [Open-Meteo](https://open-meteo.com/)'s
free forecast + archive APIs.

- **Multiple locations** — add any place via Open-Meteo's geocoding
  search; they stack in a single card.
- **Time-window picker** — 1d / 7d / 14d / 30d / 90d, inclusive of today.
  Uses the forecast endpoint (`past_days` + `forecast_days=1`) for windows
  up to 92 days and falls back to the archive endpoint beyond that.
- **Rain *and* net water** — alongside the rain total, each location shows
  `rain − ET₀` for the same window. Amber when the balance is negative
  (drying out), soft green when positive (gaining). This is the number to
  watch if you're trying to keep new plantings or thirsty soil in mind.
- **Draggable** — grab the header and move the card anywhere. Position is
  saved.
- **Persistent config** — locations, window selection, and position are
  kept in `localStorage`, so they survive widget reloads.
- **macOS-native styling** — translucent dark card with backdrop blur,
  SF Pro typography, tabular numerals, hover/active states.

Default location is Sainte-Lucie-des-Laurentides, QC (46.13°N, 74.30°W).

---

## Quick start

```sh
git clone https://github.com/yfarjoun/rain_history_widget.git ~/.rain_history_widget
cd ~/.rain_history_widget
./install.sh
```

`install.sh` checks that Übersicht is installed (and offers to install it
via Homebrew if not), then copies `rain.jsx` into Übersicht's widgets
directory. The widget appears as soon as Übersicht picks it up — usually
within a second.

> Übersicht's file watcher ignores symlinks, so the installer uses a plain
> copy. That means a bare `git pull` doesn't update the live widget — use
> the `--update` flag below, which pulls *and* re-copies.

To update later:

```sh
cd ~/.rain_history_widget
./install.sh --update      # git pull + re-copy
```

To uninstall:

```sh
./install.sh --remove
```

---

## Installing Übersicht (if you don't have it)

Übersicht is a free macOS app that lets you put widgets on your desktop
wallpaper. You only need to install it once.

**Option A — Homebrew (recommended):**

```sh
brew install --cask ubersicht
```

(`install.sh` will offer to do this for you if it doesn't find Übersicht.)

**Option B — Direct download:**

Get the latest release from <https://tracesof.net/uebersicht/> and drag
`Übersicht.app` into `/Applications`.

**After installing, launch the app once.** Look for its small icon in the
menu bar (top-right of the screen) — that's where errors and the widget
list live. If macOS prompts you about Screen Recording or Accessibility
permissions, those aren't required for this widget; you can skip them.

---

## Manual install (no script)

If you'd rather not run `install.sh`:

```sh
cp rain.jsx ~/Library/Application\ Support/Übersicht/widgets/rain.jsx
```

Re-run that `cp` after a `git pull` to update. (Symlinks don't work —
Übersicht's file watcher ignores them.)

---

## Using the widget

- **Move it.** Grab the header (the row with the title and the gear) and
  drag. The position persists across reloads.
- **Add or remove locations.** Click the **⚙ gear icon**, then type a
  place name in the search box. Matches from Open-Meteo's geocoder appear
  as you type; click one to add it. Click the **×** next to any location
  to remove it (you must keep at least one).
- **Change the window.** Click any of the **1d / 7d / 14d / 30d / 90d**
  buttons at the bottom. The card refetches and updates in place.
- Your choices — locations, window, position — are all saved to
  `localStorage` and survive widget reloads, restarts, and updates.

### Reading the numbers

Each location row shows two values:

```
Sainte-Lucie         45 mm
                  −20 mm net
```

- **Top number:** total rainfall over the window, inclusive of today
  (today's value mixes observed precipitation so far with the model's
  forecast for the remainder of the day).
- **Bottom number:** `rain − ET₀`, where ET₀ is the FAO reference
  evapotranspiration — roughly, how much water the atmosphere pulled out
  of the soil over the same period.
  - **Negative (amber)** means the period was net-drying: even though some
    rain fell, ET₀ exceeded it and the topsoil is losing water. If you
    have shallow-rooted plants — new saplings, vegetable beds, seedlings —
    this is the number that tells you whether to water.
  - **Positive (green)** means the period was net-wetting: rain exceeded
    ET₀ and soil moisture is building up.

For new fruit tree rootstock (which can only reach water in roughly the
top 15 cm of soil), the **7 d net** is the most actionable signal. Once
it dips much below about −10 mm, those plants are running on borrowed
time — drag the hose out. Established trees with developed deep roots
can ride out weeks of mild deficit; mature drought signals are better
read at 30–60 days.

---

## Troubleshooting

- **Widget doesn't appear:** open the Übersicht menu-bar icon → click
  "Open widgets directory" and confirm `rain.jsx` is there. The menu also
  surfaces any JavaScript errors.
- **Widget shows but is blank:** open the Web Inspector (right-click the
  desktop with Übersicht focused → "Open Web Inspector for widget"). Any
  runtime error will show in the console.
- **Buttons don't do anything:** make sure you're on the latest version
  (`./install.sh --update`). Earlier versions had a `render(props)` signature
  mismatch that silently dropped clicks.
- **Values show `—`:** Open-Meteo refused or returned no data. Hover the
  dash to see the HTTP error. Check your internet connection.
- **Blur looks wrong / no transparency:** older macOS versions may not
  support `backdrop-filter`. The card still renders with its
  semi-transparent background.

---

## How it works

- The widget uses Übersicht's native state machine
  (`initialState` / `updateState` / `dispatch`) rather than React hooks, so
  it doesn't depend on the React version Übersicht happens to ship.
- `command(dispatch)` fires every `refreshFrequency` (6 hours), fetching
  both `precipitation_sum` and `et0_fao_evapotranspiration` for each
  configured location and dispatching the results into state. Window and
  location changes trigger an immediate extra fetch.
- For windows up to 92 days the forecast endpoint is used with
  `past_days = N − 1` and `forecast_days = 1`, so today's day is included
  (its value is observed-so-far + forecast-rest-of-day). Beyond 92 days
  the archive endpoint takes over with explicit `start_date` / `end_date`.
- The geocoding API
  (`https://geocoding-api.open-meteo.com/v1/search?name=…`) returns
  lat/lon + IANA timezone, which gets passed through to the data query.
- Drag works by attaching `mousemove` / `mouseup` to `document` for the
  duration of the drag and mutating the Übersicht wrapper element's
  inline `left` / `top` directly; only on `mouseup` does it dispatch
  `SET_POSITION` to persist.

### Caveats

- The default model blend (`best_match`) averages over a ~10–25 km grid
  cell, so localized convective rain — especially in mountainous areas —
  can be significantly under-reported at a single point. A higher-res
  model picker would help; see [open-meteo.com](https://open-meteo.com/)
  for what's available in your region.
- The archive endpoint (used for windows over 92 d) lags real time by
  several days, so the most recent days of a 90 d+ window may read as 0.

---

## Customizing the default

Edit `DEFAULT_LOCATIONS` at the top of `rain.jsx` to change what appears
the first time the widget loads (before anything is saved to
`localStorage`). To reset a widget that has stored config, open Übersicht's
Web Inspector for the widget and run
`localStorage.removeItem('rain-widget-config-v1')`.
