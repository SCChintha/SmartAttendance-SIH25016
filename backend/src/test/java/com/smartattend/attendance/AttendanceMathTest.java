package com.smartattend.attendance;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AttendanceMathTest {

    @Test
    void calculatesPercentageAndNullWhenZeroConducted() {
        assertThat(AttendanceMath.calculatePercentage(0, 0)).isNull();
        assertThat(AttendanceMath.calculatePercentage(3, 4)).isEqualByComparingTo(new BigDecimal("75.00"));
        assertThat(AttendanceMath.calculatePercentage(2, 3)).isEqualByComparingTo(new BigDecimal("66.67"));
    }

    @Test
    void calculatesClassesNeededToReachThreshold() {
        // 75% threshold, currently 6/10 (60%) -> need (0.75*10 - 6)/(0.25) = 1.5 / 0.25 = 6 classes (12/16 = 75%)
        assertThat(AttendanceMath.classesNeededToReachThreshold(6, 10, 75)).isEqualTo(6);
        // Already at or above threshold -> 0
        assertThat(AttendanceMath.classesNeededToReachThreshold(8, 10, 75)).isEqualTo(0);
        // 7/10 -> (7.5 - 7)/0.25 = 2 classes (9/12 = 75%)
        assertThat(AttendanceMath.classesNeededToReachThreshold(7, 10, 75)).isEqualTo(2);
    }

    @Test
    void calculatesHaversineMeters() {
        int samePoint = AttendanceMath.haversineMeters(17.385044, 78.486671, 17.385044, 78.486671);
        assertThat(samePoint).isZero();
        int nearby = AttendanceMath.haversineMeters(17.385044, 78.486671, 17.385500, 78.486671);
        assertThat(nearby).isBetween(45, 55);
    }
}
