# LabVIEW Front Panel for Android (0.1.0)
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
Initial version: one server per dashboard, up to 80 indicators, responsive reorderable grid (not free-position or per-widget resize). Numeric, LED, text, horizontal gauge/bar, scalar trend and numeric array plot. Trend samples latest values at 5 Hz, not a lossless logger. Waveform decoder displays Y only; nested clusters are list values. Unsupported types report errors. No discovery, control writes, authentication, background acquisition or multi-dashboard profiles. Auto reconnect on socket failure; quiet data becomes stale after 3 seconds. Real NI server and physical Android UI need acceptance testing. Not a safety or control interface.
