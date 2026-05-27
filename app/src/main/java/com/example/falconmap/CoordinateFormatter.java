package com.example.falconmap;

import java.util.Locale;

/**
 * Formats a (lat, lng) pair in four conventions: decimal degrees, degrees /
 * minutes / seconds, MGRS, and UTM. MGRS / UTM use the standard WGS84
 * ellipsoid via Snyder's series — accurate to a few metres for latitudes
 * within the UTM range (-80° to +84°).
 */
public final class CoordinateFormatter {

    public enum Format {
        DECIMAL("Decimal"),
        DMS("DMS"),
        MGRS("MGRS"),
        UTM("UTM");

        public final String label;
        Format(String label) { this.label = label; }

        public Format next() {
            Format[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private CoordinateFormatter() {}

    public static String format(double lat, double lng, Format format) {
        switch (format) {
            case DMS:     return dms(lat, lng);
            case MGRS:    return mgrs(lat, lng);
            case UTM:     return utm(lat, lng);
            case DECIMAL:
            default:      return decimal(lat, lng);
        }
    }

    // ---- decimal ----
    private static String decimal(double lat, double lng) {
        return String.format(Locale.US, "%.5f, %.5f", lat, lng);
    }

    // ---- DMS ----
    private static String dms(double lat, double lng) {
        return dmsComponent(lat, true) + "  " + dmsComponent(lng, false);
    }

    private static String dmsComponent(double val, boolean isLat) {
        char hemi = isLat ? (val >= 0 ? 'N' : 'S')
                          : (val >= 0 ? 'E' : 'W');
        val = Math.abs(val);
        int deg = (int) val;
        double minF = (val - deg) * 60;
        int min = (int) minF;
        double sec = (minF - min) * 60;
        return String.format(Locale.US, "%d°%02d'%04.1f\"%c", deg, min, sec, hemi);
    }

    // ---- UTM ----
    private static String utm(double lat, double lng) {
        int zone = utmZone(lng);
        double[] en = utmEastingNorthing(lat, lng, zone);
        char band = utmLatBand(lat);
        return String.format(Locale.US, "%d%c %d %d",
                zone, band, (int) en[0], (int) en[1]);
    }

    // ---- MGRS ----
    // Composed of: UTM zone + lat band + 2-letter 100 km square + 5-digit easting + 5-digit northing.
    private static String mgrs(double lat, double lng) {
        if (lat > 84 || lat < -80) return decimal(lat, lng); // UPS not supported
        int zone = utmZone(lng);
        char band = utmLatBand(lat);
        double[] en = utmEastingNorthing(lat, lng, zone);
        double easting = en[0];
        double northing = en[1];

        // 100 km column letter — three sets cycling every three zones.
        String colSet;
        int setIdx = (zone - 1) % 3;
        if (setIdx == 0)      colSet = "ABCDEFGH";
        else if (setIdx == 1) colSet = "JKLMNPQR";
        else                  colSet = "STUVWXYZ";
        int colIdx = ((int) easting / 100000) - 1;
        if (colIdx < 0) colIdx = 0;
        if (colIdx > 7) colIdx = 7;
        char colLetter = colSet.charAt(colIdx);

        // 100 km row letter — offset by 5 for even zones, repeats every 2 000 000 m.
        String rowSet = (zone % 2 == 1)
                ? "ABCDEFGHJKLMNPQRSTUV"
                : "FGHJKLMNPQRSTUVABCDE";
        int rowIdx = ((int) (northing % 2000000)) / 100000;
        char rowLetter = rowSet.charAt(rowIdx);

        int e = ((int) easting) % 100000;
        int n = ((int) northing) % 100000;
        return String.format(Locale.US, "%d%c %c%c %05d %05d",
                zone, band, colLetter, rowLetter, e, n);
    }

    // ---- shared UTM helpers ----
    private static int utmZone(double lng) {
        return (int) Math.floor((lng + 180) / 6) + 1;
    }

    private static char utmLatBand(double lat) {
        // Bands C–X, 8° each, skipping I and O.
        String letters = "CDEFGHJKLMNPQRSTUVWX";
        int idx = (int) Math.floor((lat + 80) / 8);
        if (idx < 0) idx = 0;
        if (idx > 19) idx = 19;
        return letters.charAt(idx);
    }

    /** Returns {easting, northing} in metres for the given UTM zone. */
    private static double[] utmEastingNorthing(double lat, double lng, int zone) {
        final double a = 6378137.0;                       // WGS84 semi-major
        final double f = 1.0 / 298.257223563;
        final double k0 = 0.9996;
        final double e2 = f * (2 - f);
        final double ep2 = e2 / (1 - e2);

        double lambda0 = Math.toRadians((zone - 1) * 6 - 180 + 3);
        double phi = Math.toRadians(lat);
        double lambda = Math.toRadians(lng);

        double sinPhi = Math.sin(phi);
        double cosPhi = Math.cos(phi);
        double tanPhi = Math.tan(phi);

        double N = a / Math.sqrt(1 - e2 * sinPhi * sinPhi);
        double T = tanPhi * tanPhi;
        double C = ep2 * cosPhi * cosPhi;
        double A = cosPhi * (lambda - lambda0);

        double M = a * ((1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * e2 * e2 * e2 / 256) * phi
                - (3 * e2 / 8 + 3 * e2 * e2 / 32 + 45 * e2 * e2 * e2 / 1024) * Math.sin(2 * phi)
                + (15 * e2 * e2 / 256 + 45 * e2 * e2 * e2 / 1024) * Math.sin(4 * phi)
                - (35 * e2 * e2 * e2 / 3072) * Math.sin(6 * phi));

        double easting = k0 * N * (A
                + (1 - T + C) * A * A * A / 6
                + (5 - 18 * T + T * T + 72 * C - 58 * ep2) * Math.pow(A, 5) / 120)
                + 500000;

        double northing = k0 * (M + N * tanPhi * (
                A * A / 2
                        + (5 - T + 9 * C + 4 * C * C) * Math.pow(A, 4) / 24
                        + (61 - 58 * T + T * T + 600 * C - 330 * ep2) * Math.pow(A, 6) / 720));
        if (lat < 0) northing += 10000000;

        return new double[]{easting, northing};
    }
}
