# FalconMap (Tactical GEOINT)

An **offline-first** tactical mapping application for field use in network-denied environments. Built for fast vector tile rendering, on-device geocoding, and secure operation without any internet dependency.

> **Status:** Active Development · **Platform:** Android (minSDK 24) · **Engine:** MapLibre Native

---

## 🛰️ Overview

FalconMap renders high-performance vector maps entirely from on-device data. It features a ruggedized "Tactical View" interface optimized for low-light environments and high-stress operational use.

### Key Capabilities:
- **On-Demand Downloads**: Search any global location and cache vector tiles locally.
- **Ruggedized UI**: High-contrast dark theme with monospaced coordinate readouts.
- **Tactical Overlays**: Mark waypoints, track movements, and measure distances.
- **Pure Offline**: Zero network calls during operation; handles map data via local SQLite (.mbtiles).

---

## 🏗️ Architecture

The app follows a modern **MVVM + Repository** pattern to isolate the complex rendering and background sync logic.

```text
+-----------------------------------------------------------+
|                        UI LAYER                           |
|   MapActivity  |  SearchActivity  |  Tactical Controls    |
+-----------------------------------------------------------+
|                   PRESENTATION LAYER                      |
|            ViewModels  |  LiveData  |  Insets             |
+-----------------------------------------------------------+
|                    DOMAIN / DATA LAYER                    |
|   +-------------------+           +-------------------+   |
|   |  Offline Manager  | <-------> |  Geocoding Engine |   |
|   |  (MapLibre SDK)   |           |    (Nominatim)    |   |
+---+-------------------+-----------+-------------------+---+
|                      LOCAL STORAGE                        |
|   .mbtiles database  |  Metadata Cache  |  GPS Sensors    |
+-----------------------------------------------------------+
```

---

## 🛠️ Technology Stack

| Concern | Choice | Rationale |
| :--- | :--- | :--- |
| **Map Rendering** | MapLibre Native | Native GPU rendering with .mbtiles support |
| **Data Format** | Vector Tiles | Significant storage savings vs raster tiles |
| **Geocoding** | Nominatim (OSM) | Reliable global search (requires sync) |
| **Background Sync** | WorkManager | Resumable, battery-efficient downloads |
| **Tactical UI** | Material 3 | Modern, accessible components with custom styling |

---

## 🚀 Getting Started

1. **Clone the repository.**
2. **Build** using Android Studio (API 24+).
3. **Search** for an Area of Operation (AO) in the Search tab.
4. **Download** the region.
5. **Switch to Offline Mode** to verify zero-network operation.

---

## ⚔️ Tactical Controls

- **MARK**: Drops a waypoint at the current map center.
- **TRACK**: Engages live breadcrumb tracking of your movement.
- **RULER**: Digital tool for measuring distance between coordinates.
- **CLR**: Instantly wipes all active tactical overlays for security.

---

## 🔒 Security & Privacy

FalconMap is designed for privacy:
- **No Telemetry**: No tracking, no crash reports sent to external servers.
- **Local Data**: All mission data (waypoints/tracks) stays on the device.
- **Scoped Storage**: Files are kept within app-private directories.

---
*FalconMap — Precision Intelligence in the Palm of Your Hand.*
