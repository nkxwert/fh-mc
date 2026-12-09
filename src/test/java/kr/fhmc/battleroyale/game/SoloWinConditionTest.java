package kr.fhmc.battleroyale.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoloWinConditionTest {

    private final SoloWinCondition condition = new SoloWinCondition();

    private static Participant player(String name, boolean alive) {
        Participant p = new Participant(UUID.randomUUID(), name);
        if (!alive) {
            p.eliminate(0, 0);
        }
        return p;
    }

    @Test
    void 두명_이상_생존이면_계속() {
        assertTrue(condition.check(List.of(player("a", true), player("b", true), player("c", false)), 3).isEmpty());
    }

    @Test
    void 마지막_한명이_승리() {
        Participant winner = player("a", true);
        WinResult result = condition.check(List.of(winner, player("b", false)), 2).orElseThrow();
        assertEquals(List.of(winner.id()), result.winners());
    }

    @Test
    void 아무도_없으면_무승부() {
        WinResult result = condition.check(List.of(player("a", false), player("b", false)), 2).orElseThrow();
        assertTrue(result.isDraw());
    }

    @Test
    void 혼자_시작한_테스트_게임은_살아있는_동안_계속() {
        assertTrue(condition.check(List.of(player("a", true)), 1).isEmpty());
        assertTrue(condition.check(List.of(player("a", false)), 1).orElseThrow().isDraw());
    }
}
