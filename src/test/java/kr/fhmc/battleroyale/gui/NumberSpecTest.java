package kr.fhmc.battleroyale.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NumberSpecTest {

    @Test
    void 증감과_범위_제한() {
        NumberSpec spec = NumberSpec.integer(1, 100, 1, 10);
        assertEquals(6, spec.adjust(5, Adjust.INCREASE));
        assertEquals(4, spec.adjust(5, Adjust.DECREASE));
        assertEquals(15, spec.adjust(5, Adjust.INCREASE_BIG));
        assertEquals(1, spec.adjust(5, Adjust.DECREASE_BIG));
        assertEquals(100, spec.adjust(95, Adjust.INCREASE_BIG));
        assertEquals(5, spec.adjust(5, Adjust.NONE));
    }

    @Test
    void 소수_반올림() {
        NumberSpec spec = NumberSpec.decimal(0, 10, 0.25, 1, 2);
        assertEquals(1.25, spec.adjust(1.0, Adjust.INCREASE));
        assertEquals(0.1, spec.adjust(0.35, Adjust.DECREASE), 1e-9);
        assertEquals("1.5", spec.format(1.5));
        assertEquals("2", spec.format(2.0));
    }

    @Test
    void 입력_파싱() {
        NumberSpec time = NumberSpec.seconds(10, 3600, 30, 300);
        assertEquals(900, time.parse("15분"));
        assertThrows(IllegalArgumentException.class, () -> time.parse("5"));      // 범위 미만
        assertThrows(IllegalArgumentException.class, () -> time.parse("이상함"));
        assertEquals("15분", time.format(900));

        NumberSpec dec = NumberSpec.decimal(0, 10, 0.25, 1, 2);
        assertEquals(2.5, dec.parse("2,5"));
        assertThrows(IllegalArgumentException.class, () -> dec.parse("11"));
        assertThrows(IllegalArgumentException.class, () -> dec.parse("NaN"));
    }
}
