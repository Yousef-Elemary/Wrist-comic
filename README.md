# Wrist Comic

A native Android app that turns Oraimo Watch 2R data (via Health Connect) into health insights, told as a sarcastic comic book. Each day is a new "issue" starring Captain Pulse.

> Not a medical device. It shows trends from a wrist sensor, not diagnoses. If SpO2 stays low or resting heart rate stays high for several days, or you feel unwell, talk to a doctor.

## Features

**Phase 1 (Health Connect)**
- Sleep score from duration, bedtime regularity, heart rate and SpO2 during sleep
- Recovery score from resting HR (vs your own baseline), sleep and recent load
- 14-day trends: sleep, resting and average heart rate, SpO2, steps, workouts
- Sleep debt, best bedtime window, weekday vs weekend drift, resting HR vs sleep
- Training load vs recovery, with a daily "train or take it easy" verdict
- Sedentary-stretch detection and an illness early warning (resting HR up + SpO2 down)
- Tips that quote your own numbers

**Phase 2 (optional)**
- Sleep stages (deep, light, REM, awake): an Accessibility Service copies the totals from the oraimo app's Sleep screen. It reads only the oraimo app and keeps everything on the phone. Stages count for 10 of the 100 sleep-score points.
- Tension meter: a rough guess from heart rate while awake and sitting still vs your sleeping baseline. This watch has no HRV, so it is not a stress score.

## Requirements
- Android 8.0+ (minSdk 26) with Health Connect installed
- The oraimo Health app connected to Health Connect (steps, sleep, heart rate, SpO2, exercise)
- Tip: set the watch's heart-rate measurement interval to the shortest option

## Build without Android Studio
1. Put all project files in a GitHub repo (keep the folder structure, including `.github/workflows/build.yml`).
2. Open the **Actions** tab, run **Build APK** (it also runs on every commit).
3. When it finishes, download the `wristcomic-debug-apk` artifact and unzip it.
4. Install `app-debug.apk` on your phone (allow installs from unknown sources).

The build uses JDK 17, Gradle 8.9, Android Gradle Plugin 8.5.2, Kotlin 1.9.24 and Jetpack Compose.

## First run
1. Open the app and tap **GRANT POWERS** to allow Health Connect read access (sleep, heart rate, resting heart rate, SpO2, steps, exercise).
2. Wear the watch overnight. Sleep and recovery need at least one full night; best-bedtime and trends fill in over about a week; training load needs about 3 weeks.

## Sleep stage reader (Chapter 8)
1. Tap **OPEN ACCESSIBILITY** and switch on "Wrist Comic stage reader". If the switch is greyed out: Settings > Apps > Wrist Comic > menu > **Allow restricted settings**, then try again.
2. Tap **FIND ORAIMO APP**, then **OPEN ORAIMO**.
3. Open the Sleep page, wait 2 seconds, return to Wrist Comic and tap **NEXT ISSUE**.

If nothing is captured, tap **WHAT DID IT SEE?** to view the raw text the reader saw, and use it to adjust `StageParser.kt`. The reader only works if the oraimo app exposes its text to Android accessibility.

## Privacy
All data is read and analyzed on the device. The app has no internet permission and sends nothing anywhere. The stage reader ignores every app except oraimo.

## Project layout
- `Analysis.kt`: scores, baselines, insights, tension estimate
- `HealthRepo.kt`: Health Connect reads
- `Story.kt`: the sarcastic text
- `ComicUi.kt`, `Screens.kt`, `Phase2Ui.kt`: comic-style Compose UI
- `StageParser.kt`, `StageStore.kt`, `SleepStageService.kt`: sleep-stage reader

## License
Apache License 2.0. See `LICENSE` and `NOTICE`.
