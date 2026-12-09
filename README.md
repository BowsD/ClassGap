# ClassGap

**A schedule and productivity organizer for working students and student freelancers.**

ClassGap is a native Android app built in Java. It brings class schedules, assignments, work commitments, and freelance projects into one dashboard. The Gap Time Finder shows how much time remains before your next commitment.

## Dashboard Preview

<p align="center">
  <img src="docs/images/classgap-dashboard.jpeg" alt="ClassGap Home dashboard showing the available gap, priority task, today's schedule, and five navigation tabs" width="380">
</p>

## Features

- **Home** shows today’s schedule, available time, upcoming assignments, and work progress.
- **Calendar** supports editable weekly class timetables and finds free blocks between activities.
- **Acads** tracks assignments with descriptions, categories, due dates, and reminders.
- **Work** tracks projects, clients, deadlines, and payments in Philippine pesos.
- **Settings** lets you edit your profile, switch themes, and adjust planning hours and the minimum gap length.

## First launch

Start at the **Hello** screen, enter your name and birthdate, and choose a default avatar. ClassGap calculates your age from your birthdate and opens the Home dashboard.

## Build and run

1. Clone or download this repository and open it in Android Studio.
2. Install Android SDK 37 if prompted, then let Gradle sync.
3. Choose a device or emulator running Android 14 (API 34) or newer, then click **Run**.

To build a debug APK, run `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on macOS or Linux. The APK is written to `app/build/outputs/apk/debug/`.
