package de.campusshop.dispatch.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ST unit-test placeholder for ChargeCalculator (C1, Q1).
 * TODOs are planned work; there are no executable tests in this class yet.
 */
class ChargeCalculatorTest {
    // TODO: Check the pricing formula with non-zero weight and fuel surcharge.
    // TODO: Check amounts below, at and above a half-cent rounding boundary.
    // TODO: Check that results have two decimal places and use HALF_UP rounding.
    // TODO: Include exact-cent results and zero-surcharge tariffs.

    ChargeCalculator chargeCalculator;

    @BeforeEach
    void setUp() {
        chargeCalculator = new ChargeCalculator();
    }

    @Test
    void calculatesChargeWithFuelSurcharge() {
        // Arrange: create a Tariff and parcel weight.


        // Act: call chargeCalculator.charge(...).

        // Assert: compare the result with an independently calculated amount.
    }

}
