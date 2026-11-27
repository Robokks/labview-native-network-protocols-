# LabVIEW Front Panel for Android (0.2.1)
Native Java Android app, read-only DataSocket v3, no PC gateway or WebView.
Uses the wire format documented by this repository. Android 8+.
## Setup
1. Run NI DataSocket Server on the Windows PC. Publish each item from LabVIEW using DataSocket Open (Write), Write in a loop, Close on exit.
2. Install Tailscale on PC and Android, sign into the authorized tailnet. Verify tailnet policy permits TCP 3015 to the PC. Windows firewall should permit TCP 3015 from the authorized Tailscale peers only. Do not expose the port publicly. DSTP has no built-in TLS.
3. Install the debug APK from Actions artifact Android-dashboard-debug. In the app tap Connect, enter Tailscale IPv4 or MagicDNS hostname and port 3015. Demo runs without a server.
4. In Edit tap + Add; specify label, item (e.g. MotorSpeed), unit, range, precision and indicator type. Tap existing tiles to edit or delete. Long press and drag to reorder; Grid changes column count. Run locks the dashboard against editing. Layout and connection settings are saved locally.
5. DataSocket mode 3 is used; no writes. Publish existing items before connecting. The server can return zero for a new/reset item; that is not proof that the rig is running. Use a separate publisher heartbeat signal if needed.
## Build and tests
JDK 17, Gradle 8.9, Android SDK 35. From this directory: gradle :app:testDebugUnitTest :app:assembleDebug.
Actions runs the same commands and uploads APK and test report. Local tests cover handshake encoding, mode 3, captured 2D array and attributed scalar, frame size and fragmented read, and mock server.
## Limits
Initial version: one server per dashboard, up to 80 indicators, responsive reorderable grid (not free-position or per-widget resize). Numeric, LED, text, analog dial gauge and horizontal bar, scalar trend and numeric array plot. Trend samples latest values at 5 Hz, not a lossless logger. Waveform decoder displays Y only; nested clusters are list values. Unsupported types report errors. No discovery, control writes, authentication, background acquisition or multi-dashboard profiles. Auto reconnect on socket failure; quiet data becomes stale after 3 seconds. Real NI server and physical Android UI need acceptance testing. Not a safety or control interface.

## Tag mapping
Tags menu: enter multiple item names (one per line), save, connect; snapshot shows detected data type, array length and first six indexed values. Indicators can bind by choosing a tag or typing an item name. A blank index means direct scalar/whole numeric array; a nonnegative index selects one element (zero-based). Invalid index/type is shown as a binding error, never silently substituted. Indicator tags and independently configured tags share one deduplicated subscription set. Multiple tags on one host are supported, not multiple servers. Tags are user-entered, not server-discovered.

## Dependency-free CI build
GitHub Actions now runs `bash ci/test-protocol.sh` and `bash ci/build-apk.sh` using JDK 17 and Android SDK 35 / Build Tools 35.0.0, without Gradle or Maven. Gradle files remain for Android Studio. APK is debug-signed, and CI uses a newly generated key unless a persistent debug keystore is supplied; upgrading across separately signed builds requires uninstalling the previous app (which deletes saved app data). The APK is verified with apksigner before upload. Production signing is not configured.

## Analog gauge (0.2.1)
Gauge uses a 270-degree instrument dial with graduated ticks, configured engineering scale, live needle, digital readout and unit. Above/below range retains the true value and clamps the needle with a warning. Invalid/stale data removes the needle. The Bar indicator remains horizontal. Dial geometry has standalone tests; device rendering is not yet verified.

## Version 0.5.0
System/dark/light themes, translucent gradient glass-style cards (not actual background blur), multiple dashboard pages, snap-to-grid canvas, resizing, group movement, widget locks, templates, JSON layout backup, tag search, heartbeat freshness, rolling trends, alarm acknowledgements and local alarm history, CSV logger. CSV: configure one channel per line (Tag or Tag[index]); full arrays use JSON in a quoted CSV cell; quality accompanies each value. Logging is interval-based latest-value sampling (100–60000 ms), not lossless acquisition; it stops when the Activity leaves the foreground. Files are chosen via Android document picker; writer queue is bounded and errors stop recording. No write/control access. Trend history is volatile and limited to 300 samples. XY expects interleaved x,y pairs sharing configured axis range. Waveform shows samples by index, not calibrated time. GUI and real rig acceptance tests remain required.
