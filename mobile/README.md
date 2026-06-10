# Mobile (iOS + Android)

Prep material for the iOS + Android home-screen widget port. Nothing in
here compiles in the desktop repo — it's specification and reference
code to drop into Xcode / Android Studio projects on your dev machine.

See the top-level [plan](../README.md) for context and the project
timeline. This directory is structured to be split into its own repo
(`rain_history_mobile`) if/when that makes sense; for now it lives here
so the spec and the macOS widget evolve together.

## Layout

```
mobile/
├── spec/
│   ├── api.md         — Open-Meteo endpoints, fields, window math
│   └── design.md      — widget visual + interaction spec
├── ios/
│   ├── README.md      — Xcode project setup notes
│   └── snippets/
│       └── OpenMeteo.swift   — reference URL + parsing code
└── android/
    ├── README.md      — Android Studio project setup notes
    └── snippets/
        └── OpenMeteo.kt      — reference URL + parsing code
```

## How to use this directory

When you're ready to start the iOS build:

1. Read `spec/api.md` and `spec/design.md` end-to-end.
2. Create a new Xcode project (App + Widget Extension targets), add an
   App Group entitlement to both, set the group identifier on both.
3. Drop `ios/snippets/OpenMeteo.swift` into the shared sources, adjust
   namespace.
4. Follow `ios/README.md` for the remaining wiring.

Same flow for Android with `android/`.
