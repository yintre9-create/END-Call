# Auto End Call (Android)

Hangs up any phone call automatically after N minutes.

## How it works
- A foreground service listens to the phone's call state.
- When a call goes active (`OFFHOOK`), a timer starts for your chosen minutes.
- Optional: the phone vibrates 30 s before the limit.
- When time is up it calls `TelecomManager.endCall()`.
- When the call ends normally, the timer is cancelled.
- Restarts automatically after reboot if it was switched on.

Requires Android 9 (API 28) or newer.

## Build
**Android Studio:** File → Open → this `AutoEndCall` folder → let it sync → Run (or Build → Build APK).

**GitHub (no install needed):** push this folder to a GitHub repo; the workflow in
`.github/workflows/build.yml` builds the APK. Download it from the run's *Artifacts*.

## Use
1. Install the APK, open the app.
2. Type the minutes, tap **Save**.
3. Turn on **Auto end calls** and allow the phone + notification permissions.
4. Keep the notification ("Watching calls…") — that's what keeps it running.

## Notes
- For outgoing calls the timer starts when you press dial (Android reports
  `OFFHOOK` then), so ringing time counts toward the limit.
- On Xiaomi / Oppo / Vivo / Huawei etc. set the app's battery setting to
  **No restrictions** / allow **Autostart**, or the system may kill the service.
- `endCall()` is deprecated since Android 10 but still works on most phones.
  If a phone refuses it, the notification will say "Could not end the call".
