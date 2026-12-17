package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.miophas.singularity_iteration.common.util.EuText;
import org.junit.jupiter.api.Test;

/**
 * The one short EU form (0.1.11.367): SI prefixes, a decimal point whatever the system language, at most three
 * significant digits. Moved here from a GameTest in 0.1.11.370: it needs no running game.
 */
class EuTextTest {
    @Test
    void compactUsesSiPrefixes() {
        assertEquals("0", EuText.compact(0));
        assertEquals("9,999", EuText.compact(9_999));
        assertEquals("12.3k", EuText.compact(12_345));
        assertEquals("999k", EuText.compact(999_400));
        assertEquals("1M", EuText.compact(999_999));
        assertEquals("1.5M", EuText.compact(1_500_000));
        assertEquals("2G", EuText.compact(2_000_000_000L));
        assertEquals("1.5T", EuText.compact(1_500_000_000_000L));
        assertEquals("-15k", EuText.compact(-15_000));
        assertEquals("9.22E", EuText.compact(Long.MAX_VALUE));
    }

    @Test
    void groupedBelowKeepsWholeNumbersUnderTheLimit() {
        assertEquals("9,999,999", EuText.compact(9_999_999, 10_000_000));
        assertEquals("10M", EuText.compact(10_000_000, 10_000_000));
    }

    @Test
    void preciseKeepsFourDigits() {
        assertEquals("844.8k", EuText.precise(844_800));
    }
}
