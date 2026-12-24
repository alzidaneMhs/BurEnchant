package io.github.azenenen.burenchant.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModelTest {

    @Test
    void idIsNormalisedAndComparable() {
        assertEquals(new EnchantmentId("burenchant", "inferno"), EnchantmentId.parse(" BurEnchant:Inferno "));
        assertEquals("burenchant:inferno", EnchantmentId.parseWithDefault("inferno").toString());
        assertEquals("other:spell", EnchantmentId.parseWithDefault("other:spell").toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "inferno", ":", "a:", ":b", "a:b:c", "a:b c", "a:../b", "a:b/c", "a:b.c", "burենchant:x"})
    void malformedIdIsRejected(String text) {
        assertThrows(IllegalArgumentException.class, () -> EnchantmentId.parse(text));
    }

    @Test
    void levelOneEqualsBaseAndLimitsApply() {
        ScaledValue linear = new ScaledValue(ScaledValue.Mode.LINEAR, 2, 1.5, 0, 6);
        assertEquals(2, linear.at(1));
        assertEquals(5, linear.at(3));
        assertEquals(6, linear.at(10));
        ScaledValue multiplied = new ScaledValue(ScaledValue.Mode.MULTIPLICATIVE, 3, 2, 0, 100);
        assertEquals(3, multiplied.at(1));
        assertEquals(12, multiplied.at(3));
        assertEquals(7, ScaledValue.fixed(7).at(50));
        assertThrows(IllegalArgumentException.class, () -> ScaledValue.fixed(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> ScaledValue.fixed(Double.POSITIVE_INFINITY));
    }
}
