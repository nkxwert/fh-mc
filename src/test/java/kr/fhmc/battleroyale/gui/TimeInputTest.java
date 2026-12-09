package kr.fhmc.battleroyale.gui;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeInputTest {

    private static int sec(String s) {
        OptionalInt r = TimeInput.parse(s);
        assertTrue(r.isPresent(), "파싱 실패: " + s);
        return r.getAsInt();
    }

    @Test
    void 여러_형식() {
        assertEquals(900, sec("900"));
        assertEquals(900, sec("15분"));
        assertEquals(900, sec("15m"));
        assertEquals(90, sec("1:30"));
        assertEquals(90, sec("1분 30초"));
        assertEquals(90, sec("1분30초"));
        assertEquals(45, sec("45초"));
        assertEquals(45, sec("45s"));
        assertEquals(3900, sec("1시간 5분"));
        assertEquals(3600, sec("1h"));
        assertEquals(120, sec(" 2M "));
    }

    @Test
    void 잘못된_입력() {
        assertTrue(TimeInput.parse("").isEmpty());
        assertTrue(TimeInput.parse("abc").isEmpty());
        assertTrue(TimeInput.parse("1:75").isEmpty());
        assertTrue(TimeInput.parse("-5").isEmpty());
        assertTrue(TimeInput.parse("분").isEmpty());
        assertTrue(TimeInput.parse(null).isEmpty());
    }
}
