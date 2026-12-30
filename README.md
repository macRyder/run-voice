# Run Voice

**Hear your distance, time, pace and heart rate while Google Health records your run.**

The Fitbit Air has no screen, and as of December 2026 Google Health's own spoken cues don't work with it.
Run Voice is a small Android app that fills the gap. Start a run in Google Health and it starts talking in your headphones:

> "2 kilometres. Time 11 minutes 4 seconds. Pace 5 minutes 32. Heart rate 152."

End the run in Google Health and it says your totals, then stops.

**[Download the latest version](https://github.com/macRyder/run-voice/releases/latest)**

<img src="docs/screenshot.png" alt="Run Voice settings: setup checklist, how often to speak and which numbers to say" width="270">

## Why use it

- **One recording.** You no longer need to record in a second app just to hear your stats, then delete the duplicate.
- **The same numbers.** It speaks the distance, time and heart rate Google Health shows. Pace is worked out from them.
- **Nothing to start.** It begins and ends with your run in Google Health.
- **Your choice.** Hear updates by distance, by time or both, in kilometres or miles, and pick what it says.
- **Private.** It has no internet permission, no account, no ads and no tracking.

## What you need

- An Android phone with the Google Health app, set up with your Fitbit Air
- Headphones, or the phone's speaker

There is no iPhone version.

## Install

1. On your phone, open the [latest release](https://github.com/macRyder/run-voice/releases/latest) and download the `.apk` file.
2. Open it. If Android asks, allow your browser to install apps.
3. Open Run Voice and work through the three **Setup** buttons:
   1. **Allow reading Google Health's run.** Turn on Run Voice in the list that opens.
   2. **Keep speaking with the screen off.** Without this, some phones silence the app in your pocket.
   3. **Allow notifications.** This shows the "Say it now" and "Stop" buttons during a run.
4. Tap **Hear a sample** to check the voice and volume.

**Is the first step greyed out or blocked?** Android does this for apps installed outside the Play Store.
Open your phone's Settings > Apps > Run Voice, tap the menu in the top corner, choose
**Allow restricted settings**, then try again.

## Use it

1. Start a run in Google Health. You'll hear "Run Voice on".
2. Lock your phone and run.
3. End the run in Google Health.

To hear your numbers at any moment, pull down your notifications and tap **Say it now**.

**Using Strava?** Google Health can send your runs there by itself: Connections > Partner apps > Strava >
Activity writing. Then there's no need to record in Strava too.

## What has been tested

This is an early version. So far it has been tested on one phone:

| | |
|---|---|
| Phone | OnePlus, Android 17 |
| Band | Fitbit Air |
| Google Health | 5.13.1, in English, using kilometres |
| Runs | Short real runs during development, and simulated runs with the screen on and off |

A full-length outdoor run, other phones, other Fitbit devices, miles and other languages have not been
tested yet. Announcements are in English. If you try one of these, please
[say how it went](https://github.com/macRyder/run-voice/issues).

## If something goes wrong

- **It never speaks.** Check that all three Setup steps show ✓, then turn up the media volume and tap **Hear a sample**.
- **It goes quiet with the screen off.** Allow Run Voice to run in the background in your phone's battery settings.
- **The numbers are wrong or missing.** Open **Last run log** in the app. It shows the exact text Google Health displayed.
  Include it when you [open an issue](https://github.com/macRyder/run-voice/issues), but note that it contains your run's
  distance, time and heart rate.

## Privacy

Android's permission for step 1 lets an app read every notification, so it's fair to be careful. Run Voice
ignores all notifications except Google Health's, and only acts on the one showing a workout in progress. The check is in
[`GoogleHealthListener.kt`](app/src/main/java/dev/runvoice/GoogleHealthListener.kt). The app has no internet
permission, so it can't send anything anywhere. It keeps a log of your last run on your phone and replaces it on the next one.

## How it works

During a run, Google Health shows a notification such as `2.41 km • 152 BPM • 13:20`. Run Voice reads that
text and speaks it. It doesn't use GPS or connect to the band.

| File | Job |
|---|---|
| `GoogleHealthListener` | Reads the notification |
| `RunText` | Turns the text into numbers |
| `Announcer` | Decides when to speak and what to say |
| `RunService` | Runs while speaking. Android 17 mutes background speech from apps without a visible service |

If a Google Health update changes the wording, `RunText` is usually the only file to fix.

Some phones freeze background apps when the screen is off, so nothing here relies on a timer. Everything
happens in response to an update from Google Health.

## Build it yourself

You need JDK 17 and the Android SDK.

```bash
git clone https://github.com/macRyder/run-voice.git
cd run-voice
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Debug builds also accept a pretend run sent from your computer, so you can test without going outside:

```bash
adb shell "cmd notification post -t 'Run in progress' runvoice-test '1 km • 152 BPM • 05:30'"
adb shell "cmd notification post -t 'Run in progress' runvoice-test 'end'"
```

Bug reports and pull requests are welcome.

## Licence

[MIT](LICENSE)

Run Voice is an independent project. It is not made, endorsed or supported by Google, Fitbit or Strava.
