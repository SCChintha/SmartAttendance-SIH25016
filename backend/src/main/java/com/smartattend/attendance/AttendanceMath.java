package com.smartattend.attendance;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class AttendanceMath {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private AttendanceMath() {
    }

    /**
     * Attendance % = (PRESENT + LATE) / (CLOSED sessions - EXCUSED - CANCELLED) * 100, rounded to 2 decimals.
     * Returns null when conducted == 0.
     */
    public static BigDecimal calculatePercentage(long attended, long conducted) {
        if (conducted <= 0) {
            return null;
        }
        return BigDecimal.valueOf(attended)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(conducted), 2, RoundingMode.HALF_UP);
    }

    /**
     * Classes needed to reach threshold = max(0, ceil((t*N - A) / (1 - t))).
     */
    public static int classesNeededToReachThreshold(long attended, long conducted, int minPercent) {
        if (conducted <= 0 || minPercent <= 0) {
            return 0;
        }
        double t = minPercent / 100.0;
        double current = (double) attended / conducted;
        if (current >= t) {
            return 0;
        }
        if (t >= 1.0) {
            return attended < conducted ? Integer.MAX_VALUE : 0;
        }
        double raw = (t * conducted - attended) / (1.0 - t);
        return Math.max(0, (int) Math.ceil(raw - 1e-9));
    }

    public static int haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return (int) Math.round(EARTH_RADIUS_METERS * c);
    }
}
