package com.example.falconmap;

import java.util.Locale;

/** Spherical-earth distance + bearing math. Good to ~0.5% for the use case. */
public final class GeoMath {

    private static final double EARTH_RADIUS_M = 6371000.0;
    private static final String[] COMPASS = {"N","NE","E","SE","S","SW","W","NW"};

    private GeoMath() {}

    /** Great-circle distance in metres (Haversine). */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLam = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2)
                  * Math.sin(dLam / 2) * Math.sin(dLam / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_M * c;
    }

    /** Initial bearing in degrees clockwise from north, 0–360. */
    public static double bearingDegrees(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dLam = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dLam) * Math.cos(phi2);
        double x = Math.cos(phi1) * Math.sin(phi2)
                - Math.sin(phi1) * Math.cos(phi2) * Math.cos(dLam);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    public static String formatDistance(double meters) {
        if (meters < 1000) return String.format(Locale.US, "%.0f m", meters);
        if (meters < 100000) return String.format(Locale.US, "%.2f km", meters / 1000);
        return String.format(Locale.US, "%.0f km", meters / 1000);
    }

    public static String formatBearing(double deg) {
        return String.format(Locale.US, "%03.0f° %s", deg, compassPoint(deg));
    }

    private static String compassPoint(double deg) {
        return COMPASS[(int) Math.floor(((deg + 22.5) % 360) / 45)];
    }
}
