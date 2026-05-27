# FalconMap

An Android offline-capable map app built on MapLibre Native and OpenStreetMap data. Search any place in the world, cache it for offline use, and read precise coordinates / bearing / distance in the field with no internet.

> Status: Active development · Platform: Android (minSdk 24, targetSdk 36) · Language: Java · Map engine: MapLibre Native 11.11.0

---

## Features

- **Vector road map** rendered by MapLibre Native using [OpenFreeMap Liberty](https://openfreemap.org) — roads, labels, POIs, buildings, no API key.
- **Global place search** via Nominatim geocoding, with a 350 ms debounced query and a free-text result list.
- **Offline regions** — pick any city or district from search results, download its tiles at zoom 10–16, and the map renders later with the device in airplane mode.
- **Downloaded-maps manager** — a second tab on the search screen lists every cached region with a one-tap *Open on map* action and a confirmation-gated delete.
- **GPS location** — `LocationComponent` renders the blue dot + heading wedge; a dedicated FAB recenters and tracks the user.
- **Compass needle** — a mini-FAB at the bottom-right rotates in lockstep with the map bearing and resets the camera to true north on tap. MapLibre's built-in top-right compass is suppressed so it never overlaps the search bar.
- **Coordinate readout in four formats** — bottom-left floating card shows the live map-centre coordinates as **Decimal**, **DMS**, **MGRS**, or **UTM**. Long-press the card to cycle formats; the choice is persisted across launches.
- **Distance + bearing to a point** — tap anywhere on the map to drop a marker; the coord card adds a second row showing great-circle distance and initial bearing (with 8-point compass label) from the current GPS fix to that marker. Tap the card to clear the marker.
- **Light-mode-only Material 3 UI** with edge-to-edge insets so the search card lands below the status bar / notch and the FAB clears the gesture nav on modern phones.

## Tech stack

| Layer | Choice | Why |
|---|---|---|
| Map engine | `org.maplibre.gl:android-sdk:11.11.0` | Free, native vector rendering, built-in `OfflineManager` |
| Tile style | [OpenFreeMap Liberty](https://openfreemap.org) | Free, no API key, no rate limits, OSM-derived |
| Geocoding | [Nominatim](https://nominatim.openstreetmap.org) | Free, no key; courtesy-rate-limited via UI debounce + custom User-Agent |
| GPS | `LocationComponent` (MapLibre) | Works without Google Play Services |
| UI | Material 3 (`com.google.android.material:1.10.0`) | `MaterialCardView`, `FloatingActionButton`, `MaterialButtonToggleGroup`, `TextInputLayout` |
| Coord math | Inline (`GeoMath`, `CoordinateFormatter`) | Snyder transverse Mercator + Haversine — no extra dependency |

No proprietary SDKs, no paid services, no API keys to manage.

## Screens at a glance

**Map screen (`MainActivity`)**
- Top: floating pill-shaped search card → opens the search screen.
- Bottom-left: coordinate card (live readout + format toggle + distance/bearing).
- Bottom-right: compass mini-FAB (reset-to-north) stacked above the GPS-recenter FAB.
- Anywhere on map: tap to drop / move a marker.

**Search / Downloaded screen (`SearchActivity`)**
- Toolbar with back arrow.
- Segmented toggle: **Search** | **Downloaded**.
- Outlined rounded search field; floating-label hint that switches between "Search any city or district" and "Filter your downloads" by mode.
- Result list (`MaterialCardView`-free flat rows): name + address, with a trailing icon that is either *download → spinner → done* or *delete* depending on row state and mode.

## Project structure

```
app/src/main/
├── AndroidManifest.xml                   MainActivity (launcher) + SearchActivity
├── java/com/example/falconmap/
│   ├── MainActivity.java                 Map, FABs, coord card, tap-marker, edge-to-edge
│   ├── SearchActivity.java               Nominatim search + OfflineManager region manager
│   ├── GeocodingService.java             Async Nominatim client (HttpURLConnection on executor)
│   ├── District.java                     Place model — name, subtitle, bbox, center, state
│   ├── DistrictAdapter.java              RecyclerView adapter for results + downloads
│   ├── DistrictRepository.java           Reads cached OfflineRegions back into Districts
│   ├── CoordinateFormatter.java          Decimal / DMS / MGRS / UTM formatters
│   └── GeoMath.java                      Haversine distance, initial bearing, 8-point compass
└── res/
    ├── layout/
    │   ├── activity_main.xml             CoordinatorLayout: map + searchCard + coordCard + fabStack
    │   ├── activity_search.xml           AppBar + segmented toggle + outlined search + list
    │   └── item_district.xml             Flat place row: title, subtitle, trailing control
    ├── drawable/                         ic_search, ic_download, ic_done, ic_delete, ic_compass,
    │                                     ic_my_location, ic_pin, ic_back
    └── values/                           colors.xml, themes.xml (Material 3 Light, light-only),
                                          strings.xml
```

## How it works

### Map rendering
`MapView` loads the style URL `https://tiles.openfreemap.org/styles/liberty`. The same URL is reused by the offline downloader so cached vector tiles always match what the live map renders.

### Place search → fly to
1. Tap the floating search card → `SearchActivity` launches via `ActivityResultLauncher`.
2. Typing is debounced 350 ms, then `GeocodingService.search()` hits Nominatim and parses each result into a `District` (with bbox from `boundingbox` and center from `lat`/`lon`).
3. Tapping a result calls `setResult(RESULT_OK)` with `EXTRA_CENTER_LAT/LNG/PLACE_NAME`; `MainActivity` animates the camera to that point.

### Offline download
1. Tap the download icon on a search result → `OfflineManager.createOfflineRegion()` is invoked with an `OfflineTilePyramidRegionDefinition` covering that bbox at zoom 10–16.
2. The region's metadata stores name, subtitle, center, and bbox as JSON so `DistrictRepository.loadDownloaded()` can rebuild the list later.
3. `OfflineRegion.OfflineRegionObserver` reports progress; the row shows a spinner while downloading, then a checkmark when complete.
4. Switching to the **Downloaded** tab shows every cached region; the trash icon calls `OfflineRegion.delete()` after a Material confirm dialog.

### Coordinate card
- The bottom-left `MaterialCardView` is two `TextView`s: top line for coordinates, bottom line for distance + bearing.
- On every camera move, `MainActivity.refreshCoordCard()` reads the map centre and writes it formatted via `CoordinateFormatter.format(lat, lng, format)`.
- When the user taps the map, `selectedMarker` is set; the card switches to showing the marker's coords and uses `GeoMath.distanceMeters(...)` + `GeoMath.bearingDegrees(...)` against `LocationComponent.getLastKnownLocation()` to fill the second line.
- Long-press cycles `CoordinateFormatter.Format` (Decimal → DMS → MGRS → UTM); the chosen value is saved to `SharedPreferences` under `coord_format`.
- Tap (with a marker set) clears the marker, hides the second line, and reverts the top line to live map-centre.

#### Sample output for (22.7196, 75.8577)
| Format | Display |
|---|---|
| Decimal | `22.71960, 75.85770` |
| DMS | `22°43'10.6"N  75°51'27.7"E` |
| MGRS | `43Q ED 38841 14230` |
| UTM | `43Q 738841 2514230` |

MGRS and UTM use a Snyder transverse-Mercator series over the WGS84 ellipsoid, accurate to a few metres for latitudes between –80° and +84°; polar regions fall back to decimal.

### Edge-to-edge insets
Both activities call `WindowCompat.setDecorFitsSystemWindows(window, false)` and apply `OnApplyWindowInsetsListener` to relevant top/bottom views so the search bar sits below the notch and the FAB stack clears the gesture nav.

## Building

```bash
git clone https://github.com/Parth-Gupta-github/FalconMap.git
cd FalconMap
./gradlew assembleDebug
```

Or open in Android Studio (Hedgehog or newer) and Run.

**Requirements:**
- Android Studio with AGP 8.8.0+
- Android SDK API 36 (compileSdk / targetSdk)
- A device or emulator running Android 7.0 (API 24) or newer
- Internet on first run (to fetch tiles and geocode); offline thereafter for any downloaded region

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Tile streaming, Nominatim search, OfflineManager downloads |
| `ACCESS_NETWORK_STATE` | Connectivity awareness |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | GPS dot + recenter via `LocationComponent` |
| `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` | Legacy, retained for OfflineManager cache on older devices |

## Roadmap

- **Persistent waypoints** — extend the current tap-marker so dropped pins survive app restarts, each with an optional label.
- **Track recording** — start/stop a breadcrumb trail rendered as a polyline overlay, persisted as GeoJSON, running in a foreground service.
- **GPX / KML import & export** — interop with Gaia, OsmAnd, Garmin tools.
- **Storage dashboard for offline regions** — show each cached region's tile count + disk size; bulk clear.
- **Reverse geocoding** — on map tap, look up the place name (Nominatim `/reverse` when online, region metadata when offline).
- **Compass-only "go to" mode** — full-screen overlay with a giant arrow + distance counter, no map needed.
- **Map style switcher** — Liberty / Positron / Bright / dark; per-region cache awareness.
- **Multi-region download queue** — wrap `OfflineManager` in a `WorkManager` queue with progress notifications.
- **Offline routing** — bundle GraphHopper or Valhalla for true offline navigation.

## License & attribution

This project depends on:
- **MapLibre Native** (BSD-2-Clause)
- **OpenStreetMap data** (ODbL) — attribution required for any map redistribution
- **Nominatim** (data ODbL, usage governed by [their policy](https://operations.osmfoundation.org/policies/nominatim/))
- **OpenFreeMap tile service** (free, OSM-derived)

Pick a license for your own code (none currently committed).
