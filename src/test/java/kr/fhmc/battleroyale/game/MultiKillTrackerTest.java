package kr.fhmc.battleroyale.game;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MultiKillTrackerTest {

    @Test
    void countsWithinWindowAndResets() {
        MultiKillTracker t = new MultiKillTracker();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertEquals(1, t.register(a, 0));
        assertEquals(2, t.register(a, 10_000));
        assertEquals(3, t.register(a, 39_000), "간격은 마지막 처치부터");
        assertEquals(1, t.register(b, 40_000), "사람마다 따로");
        assertEquals(1, t.register(a, 39_000 + MultiKillTracker.WINDOW_MILLIS + 1), "시간이 지나면 초기화");
        t.clear();
        assertEquals(1, t.register(b, 41_000));
    }

    @Test
    void labels() {
        assertEquals("더블 킬", MultiKillTracker.label(2));
        assertEquals("트리플 킬", MultiKillTracker.label(3));
        assertEquals("쿼드라 킬", MultiKillTracker.label(4));
        assertEquals("5연속 킬", MultiKillTracker.label(5));
    }
}
