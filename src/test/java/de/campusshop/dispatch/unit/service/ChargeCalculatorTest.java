package de.campusshop.dispatch.unit.service;

import de.campusshop.dispatch.service.*;

import de.campusshop.dispatch.model.Tariff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for C1/Q1: the parcel pricing formula, final HALF_UP rounding
 * and two-decimal output. Expected amounts are independently derived literals.
 * All parcel weights are positive; input validation belongs to the manifest layer.
 */
@DisplayName("C1/Q1 — Parcel charge calculation and rounding")
class ChargeCalculatorTest {

    private ChargeCalculator chargeCalculator;

    private void assertCharge(String baseFee, String pricePerKg, String surcharge,
                              String weightKg, String expected) {
        Tariff tariff = new Tariff(
                "TRF-1", "Test service",
                new BigDecimal(baseFee), new BigDecimal(pricePerKg), new BigDecimal(surcharge));

        BigDecimal actual = chargeCalculator.charge(tariff, new BigDecimal(weightKg));

        assertThat(actual).as("parcel charge").isEqualByComparingTo(new BigDecimal(expected));
        assertThat(actual.scale()).as("decimal places").isEqualTo(2);
    }

    @BeforeEach
    void setUp() {
        chargeCalculator = new ChargeCalculator();
    }

    @Test
    void calculatesChargeWithOnlyBaseFee() {
        assertCharge("4.50", "0.00", "0.00", "2.50", "4.50");
    }

    @ParameterizedTest(name = "base={0}, perKg={1}, surcharge={2}, weight={3} -> {4}")
    @CsvSource({
            "4.50, 1.20, 0.10, 2.50, 8.25",
            "6.00, 2.00, 0.15, 0.80, 8.74",
            "2.00, 0.75, 0.10, 1.25, 3.23"
    })
    void calculatesChargeWithFuelSurcharge(String baseFee, String pricePerKg,
                                          String surcharge, String weightKg, String expected) {
        assertCharge(baseFee, pricePerKg, surcharge, weightKg, expected);
    }

    @Test
    void calculatesWeightChargeWithoutFuelSurcharge() {
        assertCharge("4.50", "1.20", "0.00", "2.50", "7.50");
    }

    @Test
    void appliesFuelSurchargeWhenPricePerKgIsZero() {
        assertCharge("4.50", "0.00", "0.10", "2.50", "4.95");
    }

    @ParameterizedTest(name = "unrounded amount {0} -> {1}")
    @CsvSource({
            "4.500, 4.50",
            "4.504, 4.50",
            "4.505, 4.51",
            "4.506, 4.51",
            "4.514, 4.51",
            "4.515, 4.52",
            "4.516, 4.52",
            "4.994, 4.99",
            "4.995, 5.00",
            "4.996, 5.00"
    })
    void roundsHalfUpToTwoDecimalPlaces(String unroundedAmount, String expected) {
        // Zero variable fee and surcharge isolate rounding of the base amount.
        // 4.505 distinguishes HALF_UP from HALF_EVEN; 4.995 also checks a carry.
        assertCharge(unroundedAmount, "0.00", "0.00", "1.00", expected);
    }

    @ParameterizedTest(name = "weight {0} -> charge {1}")
    @CsvSource({
            "0.40, 1.23",
            "0.50, 1.24",
            "0.60, 1.24"
    })
    void roundsAmountsProducedByFractionalWeights(String weightKg, String expected) {
        // Independently derived pre-rounding amounts: 1.234, 1.235 and 1.236.
        assertCharge("1.23", "0.01", "0.00", weightKg, expected);
    }

    @Test
    void roundsOnlyAfterApplyingFuelSurcharge() {
        // (1.23 + 0.01 * 0.40) * 1.10 = 1.3574 -> 1.36.
        // Prematurely rounding the subtotal to 1.23 would instead produce 1.35.
        assertCharge("1.23", "0.01", "0.10", "0.40", "1.36");
    }
}
