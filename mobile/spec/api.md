# Open-Meteo API spec

The mobile apps hit the same two Open-Meteo endpoints as the macOS
widget, with the same parameter conventions. This document is the
single source of truth for how the data layer should behave.

## Endpoints

### 1. Daily weather (forecast endpoint)

```
GET https://api.open-meteo.com/v1/forecast
  ?latitude={lat}
  &longitude={lon}
  &daily=precipitation_sum,et0_fao_evapotranspiration
  &past_days={N-1}
  &forecast_days=1
  &timezone={IANA TZ or "auto"}
```

- `N` is the user-selected window in days: one of `{1, 7, 14, 30, 90}`.
- `past_days = N - 1` and `forecast_days = 1` together produce a window
  that **includes today**. Today's value is the model's
  observed-so-far + forecast-rest-of-day estimate.
- The two daily fields are returned in parallel arrays of length `N`,
  newest last.

#### Response shape (only the fields we use)

```json
{
  "daily": {
    "time": ["2025-11-12", "2025-11-13", ...],
    "precipitation_sum": [3.2, 0.0, 1.4, ...],
    "et0_fao_evapotranspiration": [1.8, 2.1, 1.6, ...]
  }
}
```

Both arrays may contain `null` for missing days. Treat `null` as `0`
when summing — this matches the widget's behavior at `rain.jsx:50`.

#### Computed values

```
rain = sum(daily.precipitation_sum)             // mm
et   = sum(daily.et0_fao_evapotranspiration)    // mm
net  = rain - et                                 // mm; negative = drying
```

Display:

- Rain headline: `round(rain)` followed by `mm`.
- Net subline: sign + `round(|net|)` + ` mm net`.
  - `net < 0` → amber tint (deficit).
  - `net >= 0` → green tint (surplus).

### 2. Geocoding

```
GET https://geocoding-api.open-meteo.com/v1/search
  ?name={query}
  &count=5
  &language=en
  &format=json
```

#### Response shape

```json
{
  "results": [
    {
      "id": 6173331,
      "name": "Sainte-Lucie-des-Laurentides",
      "admin1": "Quebec",
      "country_code": "CA",
      "latitude": 46.13333,
      "longitude": -74.3,
      "timezone": "America/Montreal"
    }
  ]
}
```

- `results` may be absent or empty for unknown queries.
- Map each result to the internal `Location` shape:
  - `id`: `"geo-{id}"` (string)
  - `name`: `"{name}, {admin1}"` (drop `admin1` if missing)
  - `sub`: `country_code` (for the secondary line in the search result)
  - `lat`, `lon`, `tz`: as returned

## Window options

| Label | Days |
|-------|------|
| 1d    | 1    |
| 7d    | 7    |
| 14d   | 14   |
| 30d   | 30   |
| 90d   | 90   |

Default window is 14d.

## Default location

If the user hasn't added a location yet:

```json
{
  "id": "sainte-lucie",
  "name": "Sainte-Lucie",
  "lat": 46.13,
  "lon": -74.30,
  "tz": "America/Montreal"
}
```

(This is a personal default for the macOS widget — for the published
mobile app, change this to something more neutral or detect the device's
locale and pick a sensible default city.)

## Refresh strategy

- Widget refresh budget: 6 hours.
- iOS: return a `Timeline` with one entry now and the next refresh date
  set 6 hours out. Trust the OS to fan refreshes across the day.
- Android: schedule a `WorkManager` periodic worker at 6h interval.
  (15-minute minimum applies in general but is irrelevant here.)
- On user action (window change, location add/remove), trigger an
  immediate refresh — same pattern as the macOS widget.

## Error handling

- HTTP non-2xx: surface a dash (`—`) for that location with the HTTP
  code as the long-press / accessibility label.
- Network failure: same — dash, with the error message attached.
- Empty `results` from geocoding: show "No matches" in the search UI.
- Stale data: if the last successful fetch was more than 24 h ago, show
  the value but in a dimmed state. (Optional v1.1.)
