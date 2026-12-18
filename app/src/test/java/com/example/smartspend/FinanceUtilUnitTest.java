package com.example.smartspend;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FinanceUtilUnitTest {

    @Test
    public void rupiah_formatsPositiveAndNegativeAmounts() {
        assertEquals("Rp5.000", FinanceUtil.rupiah(5_000));
        assertEquals("Rp25.000", FinanceUtil.rupiah(25_000));
        assertEquals("Rp150.000", FinanceUtil.rupiah(150_000));
        assertEquals("Rp900.000", FinanceUtil.rupiah(900_000));
        assertEquals("Rp1.250.000", FinanceUtil.rupiah(1_250_000));
        assertEquals("Rp25.000.000", FinanceUtil.rupiah(25_000_000));
        assertEquals("-Rp24.000", FinanceUtil.rupiah(-24_000));
        assertEquals("Rp0", FinanceUtil.rupiah(0));
    }

    @Test
    public void compactRupiah_formatsThousandsAndMillions() {
        assertEquals("Rp1.3M", FinanceUtil.compactRupiah(1_300_000));
        assertEquals("Rp2M", FinanceUtil.compactRupiah(2_000_000));
        assertEquals("Rp500K", FinanceUtil.compactRupiah(500_000));
        assertEquals("Rp750", FinanceUtil.compactRupiah(750));
    }

    @Test
    public void percent_handlesZeroLimitAndCapsAt999() {
        assertEquals(0, FinanceUtil.percent(100, 0));
        assertEquals(63, FinanceUtil.percent(1_260_000, 2_000_000));
        assertEquals(999, FinanceUtil.percent(5_000_000, 1_000));
    }

    @Test
    public void initials_extractsUpToTwoUppercaseLetters() {
        assertEquals("SP", FinanceUtil.initials("Sarah Putri"));
        assertEquals("S", FinanceUtil.initials("Sarah"));
        assertEquals("SP", FinanceUtil.initials("   "));
        assertEquals("SP", FinanceUtil.initials(null));
    }

    @Test
    public void friendlyDateLabel_identifiesTodayAndYesterday() {
        assertEquals("Today", FinanceUtil.friendlyDateLabel(new Date()));

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -1);
        assertEquals("Yesterday", FinanceUtil.friendlyDateLabel(cal.getTime()));
    }

    @Test
    public void rupiahInputHelpers_formatAndParseWithoutBreakingValues() {
        assertEquals("5.000", FinanceUtil.formatInputDigits("5000"));
        assertEquals("25.000", FinanceUtil.formatInputDigits("25000"));
        assertEquals("50.000", FinanceUtil.formatInputDigits("50000"));
        assertEquals("1.250.000", FinanceUtil.formatInputDigits("1250000"));
        assertEquals("50.000", FinanceUtil.formatInputDigits("0050.000"));
        assertEquals("", FinanceUtil.formatInputDigits(""));

        assertEquals(Long.valueOf(50_000L), FinanceUtil.parseFormattedAmount("50.000"));
        assertEquals(Long.valueOf(1_250_000L), FinanceUtil.parseFormattedAmount("1.250.000"));
        assertNull(FinanceUtil.parseFormattedAmount(""));
    }
}
