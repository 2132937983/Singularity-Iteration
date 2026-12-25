// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The written form of numbers ({@link Quantity}): limits between prefixes, rounding, shares, times and typed input. */
class QuantityTest {
    @Test
    void amounts() {
        assertEquals("0", Quantity.compact(0L));
        assertEquals("9,999", Quantity.compact(9_999L));
        assertEquals("10k", Quantity.compact(10_000L));
        assertEquals("12.3k", Quantity.compact(12_345L));
        assertEquals("999k", Quantity.compact(999_499L));
        assertEquals("1M", Quantity.compact(999_500L));
        assertEquals("1.23M", Quantity.compact(1_234_567L));
        assertEquals("40M", Quantity.compact(40_000_000L));
        assertEquals("227G", Quantity.compact(227_000_000_000L));
        assertEquals("9.22E", Quantity.compact(Long.MAX_VALUE));
        assertEquals("-9.22E", Quantity.compact(Long.MIN_VALUE));
        assertEquals("-12.3k", Quantity.compact(-12_345L));
        assertEquals("1,234,567", Quantity.compact(1_234_567L, 10_000_000L));
        assertEquals("12.3M", Quantity.compact(12_345_678L, 10_000_000L));
    }

    @Test
    void amountsWithAFraction() {
        assertEquals("0", Quantity.compact(0.0));
        assertEquals("<0.01", Quantity.compact(0.001));
        assertEquals("0.05", Quantity.compact(0.05));
        assertEquals("9.75", Quantity.compact(9.75));
        assertEquals("32", Quantity.compact(32.0));
        assertEquals("32.5", Quantity.compact(32.46));
        assertEquals("100", Quantity.compact(99.96));
        assertEquals("512", Quantity.compact(512.4));
        assertEquals("9,999", Quantity.compact(9_999.4));
        assertEquals("10k", Quantity.compact(9_999.6));
        assertEquals("—", Quantity.compact(Double.NaN));
        assertEquals("∞", Quantity.compact(Double.POSITIVE_INFINITY));
    }

    @Test
    void prices() {
        assertEquals("9,999", Quantity.precise(9_999));
        assertEquals("844.8k", Quantity.precise(844_800));
        assertEquals("2.062M", Quantity.precise(2_062_080));
        assertEquals("1M", Quantity.precise(999_990));
        assertEquals("999.9k", Quantity.precise(999_900));
    }

    @Test
    void theShortFormStaysNearTheAmountAndNeverHasMoreThanFourFigures() {
        Random random = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            long v = random.nextLong() >>> (1 + random.nextInt(62));
            String text = Quantity.compact(v);
            long back = Quantity.parse(text).orElseThrow(() -> new AssertionError(text));
            assertTrue(Math.abs(back - (double) v) <= Math.max(1, v * 0.0051), v + " -> " + text);
            assertTrue(text.length() <= 6, text);
        }
    }

    @Test
    void sharesDoNotSayFullBeforeTheyAre() {
        assertEquals("0%", Quantity.percent(0, 100));
        assertEquals("<1%", Quantity.percent(1, 1_000_000));
        assertEquals("1%", Quantity.percent(0.01));
        assertEquals("7%", Quantity.percent(0.07));
        assertEquals("29%", Quantity.percent(0.29));
        assertEquals("99%", Quantity.percent(9_999_999, 10_000_000));
        assertEquals("99%", Quantity.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals("100%", Quantity.percent(10, 10));
        assertEquals("150%", Quantity.percent(15, 10));
        assertEquals("0%", Quantity.percent(5, 0));
        assertEquals("—", Quantity.percent(Double.NaN));
        assertEquals("12.5%", Quantity.finePercent(0.125, 1));
        for (int i = 0; i <= 100; i++) assertEquals(i == 0 ? "0%" : i + "%", Quantity.percent(i / 100.0));
    }

    @Test
    void times() {
        assertEquals("0 s", Quantity.duration(0));
        assertEquals("0.05 s", Quantity.ticks(1));
        assertEquals("0.5 s", Quantity.ticks(10));
        assertEquals("45 s", Quantity.duration(45));
        assertEquals("1:00", Quantity.duration(59.7));
        assertEquals("4:40", Quantity.duration(280));
        assertEquals("1:02:05", Quantity.duration(3725));
        assertEquals("3 d 4 h", Quantity.duration(3 * 86400 + 4 * 3600 + 59));
        assertEquals("2 d", Quantity.duration(2 * 86400));
        assertEquals("∞", Quantity.duration(-1));
        assertEquals("∞", Quantity.duration(Double.POSITIVE_INFINITY));
    }

    @Test
    void fluids() {
        assertEquals("9,000 mB", Quantity.fluid(9_000));
        assertEquals("12.5 B", Quantity.fluid(12_500));
        assertEquals("1,500 B", Quantity.fluid(1_500_000));
        assertEquals("12.3k B", Quantity.fluid(12_345_678));
    }

    @Test
    void typedNumbers() {
        assertEquals(OptionalLong.of(12_000), Quantity.parse("12,000"));
        assertEquals(OptionalLong.of(12_000), Quantity.parse(" 12 000 "));
        assertEquals(OptionalLong.of(1_500_000), Quantity.parse("1.5M"));
        assertEquals(OptionalLong.of(1_500_000), Quantity.parse("1.5m"));
        assertEquals(OptionalLong.of(3_000), Quantity.parse("3k"));
        assertEquals(OptionalLong.of(-5), Quantity.parse("-5"));
        assertEquals(OptionalLong.of(500), Quantity.parse(".5k"));
        assertEquals(OptionalLong.of(Long.MAX_VALUE), Quantity.parse(Long.toString(Long.MAX_VALUE)));
        for (String bad : new String[] {"", " ", "-", "k", "1.2.3", "1k2", "abc", "99E", "9223372036854775808", "1e9"})
            assertEquals(OptionalLong.empty(), Quantity.parse(bad), bad);
        assertEquals(OptionalLong.empty(), Quantity.parse(null));
        for (String half : new String[] {"", "-", "1", "1.", "1.5", "1.5M", "12,0", ".5"}) assertTrue(Quantity.typing(half), half);
        for (String no : new String[] {"a", "1k2", "1.2.3", "--1"}) assertFalse(Quantity.typing(no), no);
    }

    @Test
    void theLanguageOfTheComputerChangesNothing() {
        Locale old = Locale.getDefault();
        try {
            for (Locale l : new Locale[] {Locale.GERMANY, Locale.forLanguageTag("ar-EG-u-nu-arab"), Locale.forLanguageTag("ru-RU")}) {
                Locale.setDefault(l);
                assertEquals("1,234.5", Quantity.exact(1234.5, 2));
                assertEquals("1.23M", Quantity.compact(1_234_567L));
                assertEquals("1:02:05", Quantity.duration(3725));
            }
        } finally {
            Locale.setDefault(old);
        }
    }
}
