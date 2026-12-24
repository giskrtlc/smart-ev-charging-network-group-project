package com.smartev.charging.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class EnergyCalculatorTest {

    private final EnergyCalculator calculator =
            new EnergyCalculator(60, new BigDecimal("0.9"), new BigDecimal("100"));

    @Test
    void appliesSimulationSpeedAndEfficiency() {
        // 60 real seconds = 1 simulated hour at 50 kW with 90 % efficiency
        assertThat(calculator.energyKwh(new BigDecimal("50"), Duration.ofSeconds(60)))
                .isEqualByComparingTo("45.000");
        assertThat(calculator.simulatedDuration(Duration.ofSeconds(60))).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void capsAtBatterySizeAndNeverGoesNegative() {
        assertThat(calculator.energyKwh(new BigDecimal("180"), Duration.ofHours(2))).isEqualByComparingTo("100");
        assertThat(calculator.energyKwh(new BigDecimal("50"), Duration.ofSeconds(-5))).isEqualByComparingTo("0");
    }
}
