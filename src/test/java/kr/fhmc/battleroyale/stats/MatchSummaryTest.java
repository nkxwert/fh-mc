package kr.fhmc.battleroyale.stats;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MatchSummaryTest {

    static GamePlayerRecord p(String name, int kills, int survived, boolean won) {
        return new GamePlayerRecord(UUID.nameUUIDFromBytes(name.getBytes()), name, -1, kills, 0, 1, survived, won, false);
    }

    @Test
    void mvpIsMostKills() {
        var list = List.of(p("A", 1, 500, true), p("B", 4, 100, false), p("C", 2, 300, false));
        assertEquals(list.get(1).id(), MatchSummary.mvp(list).orElseThrow());
    }

    @Test
    void tieBreaksByWinThenSurvival() {
        var list = List.of(p("A", 2, 100, false), p("B", 2, 50, true), p("C", 2, 300, false));
        assertEquals(list.get(1).id(), MatchSummary.mvp(list).orElseThrow(), "같은 킬이면 승리자");
        var list2 = List.of(p("A", 2, 100, false), p("C", 2, 300, false));
        assertEquals(list2.get(1).id(), MatchSummary.mvp(list2).orElseThrow(), "그다음은 오래 버틴 사람");
    }

    @Test
    void killRankingSkipsZeroAndLimits() {
        var list = List.of(p("A", 0, 1, true), p("B", 3, 1, false), p("C", 1, 1, false), p("D", 2, 1, false));
        var ranking = MatchSummary.killRanking(list, 2);
        assertEquals(List.of("B", "D"), ranking.stream().map(GamePlayerRecord::name).toList());
        assertTrue(MatchSummary.killRanking(List.of(p("A", 0, 1, true)), 5).isEmpty());
    }

    @Test
    void markMvpFlagsExactlyOne() {
        var marked = MatchSummary.markMvp(List.of(p("A", 1, 1, false), p("B", 2, 1, false)));
        assertEquals(1, marked.stream().filter(GamePlayerRecord::mvp).count());
        assertTrue(marked.get(1).mvp());
        assertTrue(MatchSummary.mvp(List.of()).isEmpty());
    }

    @Test
    void categoryParse() {
        assertEquals(StatCategory.WINS, StatCategory.parse("승리"));
        assertEquals(StatCategory.KD, StatCategory.parse("kd"));
        assertEquals(StatCategory.KD, StatCategory.parse("K/D"));
        assertEquals(StatCategory.KILLS, StatCategory.parse("킬"));
        assertNull(StatCategory.parse("x"));
    }
}
