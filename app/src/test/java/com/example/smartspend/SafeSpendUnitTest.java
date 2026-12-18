package com.example.smartspend;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SafeSpendUnitTest {

    @Test
    public void compute_standardExample_returnsExpectedDailyLimit() {
        SafeSpendActivity.DailyCalculation calc =
                SafeSpendActivity.DailyCalculation.compute(900_000, 300_000, 15);
        assertTrue(calc.valid);
        assertEquals(600_000, calc.disposableBalance);
        assertEquals(40_000, calc.dailyLimit);
        assertFalse(calc.tightLimit);
    }

    @Test
    public void compute_tightDailyLimit_flagsBelowTwentyThousand() {
        SafeSpendActivity.DailyCalculation calc =
                SafeSpendActivity.DailyCalculation.compute(400_000, 200_000, 15);
        assertTrue(calc.valid);
        assertEquals(13_333, calc.dailyLimit);
        assertTrue(calc.tightLimit);
    }

    @Test
    public void compute_zeroOrNegativeDays_returnsInvalid() {
        SafeSpendActivity.DailyCalculation zeroDays =
                SafeSpendActivity.DailyCalculation.compute(900_000, 300_000, 0);
        assertFalse(zeroDays.valid);

        SafeSpendActivity.DailyCalculation negDays =
                SafeSpendActivity.DailyCalculation.compute(900_000, 300_000, -3);
        assertFalse(negDays.valid);
    }

    @Test
    public void compute_reservedExceedsBalance_returnsInvalid() {
        SafeSpendActivity.DailyCalculation calc =
                SafeSpendActivity.DailyCalculation.compute(250_000, 400_000, 10);
        assertFalse(calc.valid);
        assertEquals(-150_000, calc.disposableBalance);
    }

    @Test
    public void compute_negativeInputs_returnsInvalid() {
        SafeSpendActivity.DailyCalculation calc =
                SafeSpendActivity.DailyCalculation.compute(-100, 0, 10);
        assertFalse(calc.valid);
    }
}
