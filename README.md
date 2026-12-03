# HealthSync (Android Local Server)

A lightweight Android background application that reads body composition metrics (**Weight** and **Body Fat Percentage**) from **Android Health Connect** (synced from Samsung Health) and serves them over a local HTTP endpoint so an **iPhone Shortcut** can log them directly into **Apple Health**—with zero cloud servers or third-party subscriptions.

---

## Features

* **Local HTTP Server:** Runs an embedded [NanoHTTPD](https://github.com/NanoHttpd/nanohttpd) server on port `8080` exposing a `/health` JSON endpoint.
* **Background Execution:** Uses an Android Foreground Service (`HealthServerService`) and `READ_HEALTH_DATA_IN_BACKGROUND` so the server stays reachable even when the screen is locked.
* **Auto-Start on Boot:** Includes a `BootReceiver` listening for `BOOT_COMPLETED` to automatically restart the server after a phone reboot.
* **Cloud APK Builds:** Automated CI workflow via GitHub Actions (`.github/workflows/build.yml`) compiles `app-debug.apk` on push—no local Android Studio required.

---

## Architecture
