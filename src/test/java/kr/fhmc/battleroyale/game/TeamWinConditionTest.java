package kr.fhmc.battleroyale.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamWinConditionTest {

    private final TeamWinCondition condition = new TeamWinCondition();

    private static Participant member(int team, boolean alive) {
        Participant p = new Participant(UUID.randomUUID(), "p", team);
        if (!alive) {
            p.eliminate(0, 0);
        }
        return p;
    }

    @Test
    void 두_팀_이상_생존이면_계속() {
        assertTrue(condition.check(List.of(member(0, true), member(1, true), member(1, false)), 2).isEmpty());
    }

    @Test
    void 한_팀만_남으면_팀원_전체_승리() {
        Participant a1 = member(0, true), a2 = member(0, false), b1 = member(1, false);
        WinResult result = condition.check(List.of(a1, a2, b1), 2).orElseThrow();
        assertEquals(0, result.team());
        assertEquals(List.of(a1.id(), a2.id()), result.winners()); // 죽은 팀원도 승리에 포함
    }

    @Test
    void 전멸이면_무승부() {
        assertTrue(condition.check(List.of(member(0, false), member(1, false)), 2).orElseThrow().isDraw());
    }

    @Test
    void 한_팀으로_시작한_테스트는_계속() {
        assertTrue(condition.check(List.of(member(0, true), member(0, true)), 1).isEmpty());
    }
}
