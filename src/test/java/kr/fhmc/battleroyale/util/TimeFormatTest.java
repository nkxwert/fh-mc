package kr.fhmc.battleroyale.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeFormatTest {

    @Test
    void 시계_형식() {
        assertEquals("00:00", TimeFormat.clock(0));
        assertEquals("12:34", TimeFormat.clock(754));
        assertEquals("1:02:05", TimeFormat.clock(3725));
        assertEquals("00:00", TimeFormat.clock(-5));
    }

    @Test
    void 한국어_형식() {
        assertEquals("45초", TimeFormat.korean(45));
        assertEquals("5분", TimeFormat.korean(300));
        assertEquals("1분 30초", TimeFormat.korean(90));
    }
}
