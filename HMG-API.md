# Rear Dashcam for HMG-API

An untested draft port of KramerTech's [Rear Dashcam](https://github.com/KramerTech/gen5-RearDashcam)
(from commit 5853c53, MIT) to an [HMG-API](https://github.com/Open-HMG/HMG-API) 2.0 mod. It records
the backup camera to a USB drive while the car is on, with an app to watch the recordings in Park.

> **This port has never run on a car.** It runs as root, takes over the backup camera and changes
> display registers while it records. The original warns that it may brick the head unit. If the
> backup camera ever fails to appear in reverse, turn the mod off and don't rely on it.

**Cars:** Ioniq 5 SE and SEL with Gen5W (up to 2024) and a plain backup camera. 360-view cars
(Limited) don't work: the recorder sees the camera type and doesn't record. HMG-API 2.0 doesn't
install alongside NEMESIS.

## What it does

- 720x480, 20 fps, no sound, one file a minute in `Dashcam` on the drive (about 1.35 GB an hour).
- Deletes the oldest files to keep 5% of the drive free.
- Mute x4 on the steering wheel moves the last two minutes to `Dashcam/Saved`, which is never deleted.
- Hands the camera back in reverse, and tries to go on recording what the reverse view shows.
- Shows a red dot in the status bar while it writes.

- **The Dashcam app** (in the app menu): browse by day and hour, step frame by frame, zoom, take
  snapshots, save and rename clips, and turn recording on or off. Only in Park.

Left out: the live mirror and the Mode button. The recordings also play on a computer (VLC).

## Build

The "HMG-API mod" workflow builds it on each push to the `hmg-api-port` branch. On a fork, turn workflows
on first, in the Actions tab. Download the `mod-test-packages` artifact from the run. Each run signs
with a new throwaway key, so remove an installed copy of the mod before installing another build.

Before installing, open the package and check that it has `dashcam.jar`, `libdashcam.so`,
`dashcam-overlay` and `app/Dashcam.apk`.

## First test: parked, somewhere open, with someone who can look behind the car

1. Install through HMG-API, apply, and allow both car commands: **rear_camera** (it won't record
   without it) and **guide_lines**. Restart.
2. Shift to R before plugging in a drive. The backup view must be normal.
3. Plug in a FAT32 or exFAT drive. Wait for the red dot in the status bar, then `hmgapid service-log recorder`.
4. With your foot on the brake, go P to R and back 20 times: quick and slow, and some within 5
   seconds of leaving R. Each time the picture and the guide lines must come up as fast as without the mod.
5. Restart the head unit and shift to R in the first 30 seconds. Do that five times.
6. Start Android Auto. The camera picture must not show over it.
7. Turn the mod off, and check R and the guide lines again.
8. Open the Dashcam app in Park: play a recording, and turn recording off and on. With recording
   going on behind it, shift to R: the backup view must come up as fast as in step 4.
9. Shift out of Park with the app open: it must close.
10. Play the files on a computer too.

Stop at the first failure, turn the mod off, and keep the logs of `recorder`, `overlay` and `watchdog`.

## What changed from the original

| Part | Here |
|---|---|
| Services | run by hmgapid, at normal priority, as reverse waits for the recorder |
| Camera | asks `rear_camera take` first; without an OK from HMG-API it stays closed |
| Guide lines | HMG-API's `guide_lines` command. If the car drops the request to turn them back on, the recorder asks the car's parking service directly, only ever for "on" |
| Opening the camera | HMG-API's answers can take a moment, so they come before the camera is opened, and the gear is read again right before opening |
| Settings | on the mod's page in HMG-API |
| The app | its own package name, `dev.skramer.dashcam.player.hmgapi`, as it isn't the original's build |
| Video codec fix | not needed: the app names the car's hardware H.264 decoder itself (CarDecoder.java), so nothing in /system changes |
| Camera, encoder and display code | the original's |

## What is and isn't checked

Checked on a PC: the recorder and the app compile against Android 4.4, except the app's player screen
(one line changed), which needs Media3 to compile; and `rear-dashcam/tools/recorder/test.sh`
covers the guide lines, the camera permission and the watchdog with a fake HMG-API. **Not checked:**
the package build, the native code's build, installing, and anything that needs the car: the camera,
reverse, the overlay helper's access to the display registers, playback, the app's tile, the red dot.

MIT, see LICENSE. Report problems with this port to whoever maintains it, not to KramerTech.
