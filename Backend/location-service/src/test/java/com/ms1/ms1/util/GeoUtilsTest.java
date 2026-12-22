package com.ms1.ms1.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoUtilsTest {

    @Test
    void samePointIsZeroKm() {
        assertThat(GeoUtils.distanceKm(36.8065, 10.1815, 36.8065, 10.1815)).isCloseTo(0.0, within(1e-9));
    }

    @Test
    void tunisToParisIsAboutFourteenEightyTwoKm() {
        double km = GeoUtils.distanceKm(36.8065, 10.1815, 48.8566, 2.3522);
        assertThat(km).isCloseTo(1482.3, within(1.0));
    }
}
