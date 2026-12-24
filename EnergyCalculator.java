package com.smartev.charging.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/** Simulates the energy drawn from a charger. */
@Component
public class EnergyCalculator {

    private final long speed;
    private final BigDecimal efficiency;
    private final BigDecimal maxEnergyKwh;

    public EnergyCalculator(@Value("${app.simulation.speed:60}") long speed,
                            @Value("${app.simulation.efficiency:0.9}") BigDecimal efficiency,
                            @Value("${app.simulation.max-energy-kwh:100}") BigDecimal maxEnergyKwh) {
        this.speed = speed;
        this.efficiency = efficiency;
        this.maxEnergyKwh = maxEnergyKwh;
    }

    public Duration simulatedDuration(Duration real) {
        return real.isNegative() ? Duration.ZERO : real.multipliedBy(speed);
    }

    public BigDecimal energyKwh(BigDecimal powerKw, Duration real) {
        BigDecimal millis = BigDecimal.valueOf(simulatedDuration(real).toMillis());
        BigDecimal energy = powerKw.multiply(efficiency).multiply(millis)
                .divide(BigDecimal.valueOf(3_600_000), 3, RoundingMode.HALF_UP);
        return energy.min(maxEnergyKwh).setScale(3, RoundingMode.HALF_UP);
    }
}
