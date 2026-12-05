package com.collabsync.backend.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PositionCalculatorTest {

    @Test
    void emptyColumnStartsAtOneStep() {
        assertThat(PositionCalculator.positionAt(List.of(), 0)).isEqualTo(PositionCalculator.STEP);
    }

    @Test
    void topOfColumnGoesBeforeFirstCard() {
        assertThat(PositionCalculator.positionAt(List.of(1024.0, 2048.0), 0)).isEqualTo(0.0);
    }

    @Test
    void bottomOfColumnGoesAfterLastCard() {
        assertThat(PositionCalculator.positionAt(List.of(1024.0, 2048.0), 2)).isEqualTo(3072.0);
    }

    @Test
    void betweenTwoCardsTakesTheMidpoint() {
        assertThat(PositionCalculator.positionAt(List.of(1024.0, 2048.0), 1)).isEqualTo(1536.0);
    }

    @Test
    void outOfRangeIndexIsClamped() {
        assertThat(PositionCalculator.positionAt(List.of(1024.0), 99)).isEqualTo(2048.0);
        assertThat(PositionCalculator.positionAt(List.of(1024.0), -5)).isEqualTo(0.0);
    }

    @Test
    void neighboursWithoutPrecisionLeftSignalRebalance() {
        double a = 1.0;
        double b = Math.nextUp(a);
        assertThat(PositionCalculator.positionAt(List.of(a, b), 1)).isNaN();
    }

    @Test
    void repeatedMidpointInsertsStayStrictlyOrdered() {
        double low = 1024.0;
        double high = 2048.0;
        for (int i = 0; i < 30; i++) {
            double mid = PositionCalculator.positionAt(List.of(low, high), 1);
            assertThat(mid).isGreaterThan(low).isLessThan(high);
            high = mid;
        }
    }
}
