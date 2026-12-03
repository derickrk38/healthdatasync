# HealthSync (Android Local Server)
The main goal is to sync Body fat percentage and weight, which I log on my Samsung Galaxy Watch 6, to Apple Health  **without** having to use a cloud service as a bridge. 
A lightweight Android background application that reads body composition metrics (**Weight** and **Body Fat Percentage**) from **Android Health Connect** (synced from Samsung Health) and serves them over a local HTTP endpoint so an **iPhone Shortcut** can log them directly into **Apple Health**—with zero cloud servers or third-party subscriptions.

---

## Features

* **Local HTTP Server:** Runs an embedded [NanoHTTPD](https://github.com/NanoHttpd/nanohttpd) server on port `8080` exposing a `/health` JSON endpoint.
* **Background Execution:** Uses an Android Foreground Service (`HealthServerService`) and `READ_HEALTH_DATA_IN_BACKGROUND` so the server stays reachable even when the screen is locked.
* **Auto-Start on Boot:** Includes a `BootReceiver` listening for `BOOT_COMPLETED` to automatically restart the server after a phone reboot.
* **Cloud APK Builds:** Automated CI workflow via GitHub Actions (`.github/workflows/build.yml`) compiles `app-debug.apk` on push—no local Android Studio required.

---

## Architecture

```
Samsung Health -> Android Health Connect -> HealthSync (NanoHTTPD :8080) -> iPhone Shortcut -> Apple Health
```

---

## API Reference

### `GET /health`

Returns the most recent weight and body fat records available in Health Connect.

**Example Request:**
```http
GET http://<android-local-ip>:8080/health
```

**Example Response (`200 OK`):**
```json
{
  "weight_lbs": 214.9,
  "weight_kg": 97.48,
  "weight_time": "2026-12-03T12:30:00Z",
  "body_fat_percent": 22.4,
  "body_fat_time": "2026-12-03T12:30:00Z"
}
```

---

## Build & Installation

### 1. Build the APK (GitHub Actions)
1. Push your changes to GitHub (or trigger **Build Android APK** manually from the **Actions** tab).
2. Once the workflow completes, download the **`health-sync-apk`** artifact and unzip `app-debug.apk`.
3. Transfer and install `app-debug.apk` on your Android device.

### 2. Configure Android Permissions
1. **Samsung Health Sync:** Open **Samsung Health → Settings → Health Connect → App permissions → Samsung Health** and enable **Write** access for *Weight* and *Body fat*.
2. **HealthSync Permissions:** Open **HealthSync** and tap **Grant Permissions & Start Server** to allow Weight, Body Fat, Background Read, and Notification permissions.
3. **Prevent Battery Killing:** Go to **Settings → Apps → HealthSync → Battery** and set it to **Unrestricted**.
4. **Static Local IP (Recommended):** Assign a DHCP reservation for your Android device in your router settings (or use Tailscale) so the IP address doesn't change.

---

## iPhone Shortcut Setup

**[Download the iPhone Shortcut (iCloud)](https://www.icloud.com/shortcuts/13fe43179ffa429d84dc1221efd7c88b)**

After installing the shortcut, open it in the Shortcuts app and update the URL in the **Get Contents of URL** action to match your Android phone's local IP address (`http://<android-local-ip>:8080/health`).

### Manual Setup
1. **Get Contents of URL:** `http://<android-local-ip>:8080/health`
2. **Get Dictionary from Input**
3. **Get Dictionary Value:** Key `weight_lbs` → **Log Health Sample** (Type: *Weight*, Unit: *lb*)
4. **Get Dictionary Value:** Key `body_fat_percent` (from the Dictionary in step 2) → **Log Health Sample** (Type: *Body Fat Percentage*)

---

## Tech Stack

* **Language:** Kotlin (JVM 17)
* **Health API:** AndroidX Health Connect (`androidx.health.connect:connect-client`)
* **HTTP Server:** NanoHTTPD (`org.nanohttpd:nanohttpd:2.3.1`)
* **CI/CD:** GitHub Actions + Gradle 8.7
