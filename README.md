# FalconMap (Android)

An **offline-first** mapping application for field use in network-denied environments. Built for fast tile rendering, on-device geospatial processing, and secure operation without any internet dependency.

> **Status:** Early development · **Platform:** Android (minSDK 24, Java) · **Toolchain:** Android Studio

---

## Table of Contents

- [Overview](#overview)
- [Design Principles](#design-principles)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Map Data Pipeline](#map-data-pipeline)
- [Data Flow](#data-flow)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Build Order / Roadmap](#build-order--roadmap)
- [Critical Design Decisions](#critical-design-decisions)
- [Security Considerations](#security-considerations)
- [Glossary](#glossary)

---

## Overview

This application renders maps **entirely from on-device data** — no Google Maps, no network tile fetches, no licensing tether. Vector map data is pre-generated on a workstation, bundled as region packs, and rendered locally on the GPU.

The app supports:

- Smooth offline map rendering (pan / zoom / rotate)
- GPS own-position tracking via on-device sensors
- User-placed markers, annotations, and tracks
- On-device geospatial processing — distance, bearing, area measurement, routing
- Military coordinate display (MGRS / UTM)

---

## Design Principles

| Principle | What it means in practice |
|-----------|---------------------------|
| **Offline-first** | Zero network calls anywhere in the runtime path. The app must function identically with the radio off. |
| **Fast access** | Tiles served from a local SQLite-backed store; GPU vector rendering keeps interaction smooth. |
| **Field-serviceable** | Map updates sideloaded via USB / SD card — no app-store dependency. |
| **Capture-aware** | Map files and database encrypted; designed to limit exposure if a device is lost. |
| **Region-modular** | Each operational area is an independent map pack — load, update, or remove individually. |

---

## Architecture

A clean **layered + MVVM** architecture. All Android Architecture Components (ViewModel, LiveData, Room) are fully supported at minSDK 24.

```
┌─────────────────────────────────────────────┐
│              UI Layer                         │
│      Activities / Fragments / Views            │
│   MapView · Overlay controls · Search UI       │
├─────────────────────────────────────────────┤
│            Presentation Layer                  │
│      ViewModels · LiveData / observable state   │
├─────────────────────────────────────────────┤
│            Domain / Use-Case Layer             │
│  Map loading · Routing · Coordinate utils       │
│  Overlay management · Marker logic              │
├─────────────────────────────────────────────┤
│              Data Layer                        │
│  ┌────────────────┐   ┌──────────────────┐   │
│  │ Map Tile Repo  │   │ App Data Repo    │   │
│  │ (.mbtiles via  │   │ (Room / SQLite:  │   │
│  │  MapLibre)     │   │  markers, units, │   │
│  │                │   │  notes, tracks)  │   │
│  └────────────────┘   └──────────────────┘   │
├─────────────────────────────────────────────┤
│           Local Storage (Device)               │
│   .mbtiles files · SQLite DB · GPS sensor       │
└─────────────────────────────────────────────┘
```

**Why layered:** the riskiest component (offline tile rendering) is isolated in the data layer, so it can be proven independently before higher layers are built on top.

---

## Technology Stack

| Concern | Choice | Rationale |
|---------|--------|-----------|
| Map rendering | **MapLibre Native (Android SDK)** | GPU vector rendering, smooth zoom/rotate, native `.mbtiles` support |
| Tile format | **MBTiles (vector preferred)** | Single SQLite file per region; portable and updatable |
| Tile generation | **planetiler / tilemaker** | Converts OSM extracts to vector tiles (pre-deployment, on workstation) |
| Satellite/raster tiles | **gdal2tiles / mb-util** | Produces raster `.mbtiles` from imagery |
| App database | **Room (over SQLite)** | Type-safe persistence for markers, tracks, annotations |
| Location | **FusedLocationProviderClient** | Battery-efficient GPS; raw `LocationManager` as fallback |
| Offline routing | **GraphHopper (offline mode)** | Clean Java API; routes from a pre-built graph, fully offline |
| Architecture | **MVVM + layered (clean)** | Testable, isolates rendering risk |
| Background tasks | **WorkManager / ExecutorService** | Deferred and parallel processing |

> **Verify before coding:** Confirm the current MapLibre Native Android version and its `minSDK` compatibility against the latest official docs. The library evolves, and minSDK 24 support should be re-checked before committing the dependency.

`osmdroid` is a viable lightweight fallback (raster-only, simpler) if a faster prototype is needed, at the cost of storage and rendering smoothness.

---

## Map Data Pipeline

Map "fastness" depends almost entirely on how tiles are stored and served. Tiles are **generated off-device, before deployment**.

```
  OpenStreetMap extract (.osm.pbf)              Satellite / topo imagery
  from Geofabrik for the AO                     (government source)
            │                                            │
            ▼                                            ▼
   planetiler / tilemaker                        gdal2tiles / mb-util
            │                                            │
            ▼                                            ▼
   vector  region.mbtiles  ◄───────┬───────►  raster  region.mbtiles
                                   │
                                   ▼
                  Bundle on device storage / SD card
                  (one .mbtiles file per region pack)
```

**Region packs:** the operator selects which area(s) to load. Each region is an independent `.mbtiles` file — this keeps storage manageable and allows updating one region without re-shipping everything.

**Where to put the files:** small regions can ship inside the APK; larger ones (potentially gigabytes) belong on app-specific external storage or a removable SD card, loaded on first launch. Handle Android's scoped storage rules accordingly.

---

## Data Flow

### App startup

1. Scan local storage for available `.mbtiles` region files.
2. MapLibre initializes with a **bundled local style JSON** pointing to the local `.mbtiles` source — no network calls.
3. Room loads saved markers, unit positions, tracks, and annotations.
4. Map renders at the last-known camera position.

### During operation (no internet)

1. GPS sensor feeds position updates via `FusedLocationProviderClient`.
2. ViewModel receives location → updates map camera and own-position marker.
3. User adds markers / annotations → persisted to Room → drawn as MapLibre symbol layers.
4. Any processing (distance, bearing, area measurement, routing) runs as **pure on-device computation** in the domain layer.

---

## Project Structure

A suggested package layout reflecting the layered architecture:

```
com.project.tacmap
├── ui/                  # Activities, Fragments, custom Views
│   ├── map/             # MapView host, overlay controls
│   └── search/          # Search / coordinate-entry UI
├── presentation/        # ViewModels, LiveData state holders
├── domain/              # Use cases: routing, coordinate utils, measurement
├── data/
│   ├── tiles/           # Map Tile Repository (MapLibre + .mbtiles)
│   └── app/             # App Data Repository (Room DAOs, entities)
└── core/                # Coordinate conversion (MGRS/UTM), crypto, helpers
```

---

## Getting Started

> Prerequisites: Android Studio, Android SDK with API 24+, a generated `.mbtiles` region file, and a matching local style JSON.

1. **Clone and open** the project in Android Studio.
2. **Add the MapLibre Native dependency** (verify the current version first).
3. **Place a test region pack** (`region.mbtiles`) and `style.json` in app assets or external storage.
4. **Run** on a device or emulator — confirm the map renders with the network disabled.
5. Proceed through the [build order](#build-order--roadmap) below.

---

## Build Order / Roadmap

Build narrow, then expand. The offline tile rendering is the riskiest piece — **prove it on day one.**

- [ ] **1. Offline rendering** — MapLibre renders a single bundled `.mbtiles` region with no network.
- [ ] **2. Own position** — GPS via `FusedLocationProviderClient`, live position marker.
- [ ] **3. Markers & tracks** — Room-backed persistence, drawn as MapLibre symbol layers.
- [ ] **4. Coordinate conversion** — MGRS / UTM display and entry utility.
- [ ] **5. Offline routing** — GraphHopper from a pre-built graph.
- [ ] **6. Security hardening** — encrypted map files and database.
- [ ] **7. Region pack management** — load / update / remove regions; sideload mechanism.

---

## Critical Design Decisions

These are **expensive to change later** — settle them before significant code is written.

| Decision | Why it matters now |
|----------|--------------------|
| **Coordinate system** | Military use typically needs MGRS or UTM. Build the conversion utility and fix the display format early — it touches the UI, domain logic, and data model. |
| **Storage location** | `.mbtiles` files can be gigabytes. Choose internal vs. app-specific external vs. removable SD up front, and design for scoped storage. |
| **Map update mechanism** | No app-store push in the field. Design an offline sideload path (USB / SD) from the start. |
| **Encryption** | Retrofitting encryption onto an existing database and tile store is costly. Decide on it before the data layer solidifies. |

---

## Security Considerations

For a controlled deployment, plan for the device itself being a threat surface:

- **Encrypted database** — use SQLCipher for the Room database.
- **Encrypted map files** — protect `.mbtiles` region packs at rest.
- **Device-capture posture** — define what happens to data if a device is lost or seized.
- **No network footprint** — the offline-first design also means no telemetry or callback traffic to leak.

---

## Glossary

| Term | Meaning |
|------|---------|
| **MBTiles** | A single SQLite file containing pre-rendered map tiles (vector or raster). |
| **Vector tiles** | Map data as geometry + attributes, styled and rendered on-device by the GPU. |
| **`.osm.pbf`** | Compressed OpenStreetMap data extract; the source for tile generation. |
| **MGRS / UTM** | Military Grid Reference System / Universal Transverse Mercator — grid coordinate systems. |
| **AO** | Area of Operations — the geographic region a map pack covers. |
| **Region pack** | One independent `.mbtiles` file covering a single operational area. |

---

*This README describes architecture and intent. Verify all third-party library versions and minSDK compatibility against current official documentation before implementation.*
