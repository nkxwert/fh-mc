package kr.fhmc.battleroyale.stats;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StatsDatabaseTest {

    @TempDir
    File dir;
    StatsDatabase db;
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

    @BeforeEach
    void open() throws Exception {
        db = StatsDatabase.open(new File(dir, "stats.db"));
    }

    @AfterEach
    void close() throws Exception {
        db.close();
    }

    static GamePlayerRecord rec(UUID id, String name, int kills, int deaths, int placement, boolean won) {
        return new GamePlayerRecord(id, name, -1, kills, deaths, placement, 100, won, false);
    }

    @Test
    void accumulatesAcrossGames() throws Exception {
        long g1 = db.recordGame(new GameRecord(0, 1000, 0, 300, "A 승리", false,
                List.of(rec(a, "A", 3, 0, 1, true), rec(b, "B", 1, 1, 2, false), rec(c, "C", 0, 1, 3, false))));
        long g2 = db.recordGame(new GameRecord(0, 2000, 0, 200, "B 승리", false,
                List.of(rec(a, "A_renamed", 1, 1, 2, false), rec(b, "B", 2, 0, 1, true))));
        assertTrue(g2 > g1);

        PlayerStats sa = db.player(a).orElseThrow();
        assertEquals("A_renamed", sa.name(), "최근 이름으로 갱신");
        assertEquals(1, sa.wins());
        assertEquals(4, sa.kills());
        assertEquals(1, sa.deaths());
        assertEquals(2, sa.games());
        assertEquals(3, sa.bestKills(), "최다 킬은 최댓값 유지");
        assertEquals(4.0, sa.kd());
        assertEquals(50.0, sa.winRate());

        assertEquals(a, db.playerByName("a_RENAMED").orElseThrow().id(), "이름 검색은 대소문자 무시");
        assertTrue(db.playerByName("없음").isEmpty());
    }

    @Test
    void rankingsAndKdMinimumGames() throws Exception {
        // A: 2승 4킬, B: 1승 5킬, C: 1판 3킬 0데스(판 수 부족으로 K/D 순위 제외)
        db.recordGame(new GameRecord(0, 1, 0, 1, "", false, List.of(rec(a, "A", 2, 0, 1, true), rec(b, "B", 3, 1, 2, false))));
        db.recordGame(new GameRecord(0, 2, 0, 1, "", false, List.of(rec(a, "A", 2, 1, 1, true), rec(b, "B", 0, 1, 2, false))));
        db.recordGame(new GameRecord(0, 3, 0, 1, "", false, List.of(rec(b, "B", 2, 0, 1, true), rec(c, "C", 3, 0, 1, false))));

        List<RankedEntry> wins = db.top(StatCategory.WINS, 10, 2);
        assertEquals(List.of(a, b), wins.stream().map(e -> e.stats().id()).toList(), "승리 0인 C는 제외");
        assertEquals(1, wins.get(0).rank());

        List<RankedEntry> kills = db.top(StatCategory.KILLS, 10, 2);
        assertEquals(List.of(b, a, c), kills.stream().map(e -> e.stats().id()).toList());

        List<RankedEntry> kd = db.top(StatCategory.KD, 10, 2);
        assertEquals(List.of(a, b), kd.stream().map(e -> e.stats().id()).toList(), "C는 2판 미만이라 K/D 순위 제외");
        assertEquals(0, db.rank(c, StatCategory.KD, 2));
        assertEquals(2, db.rank(c, StatCategory.KD, 1), "최소 판 수를 낮추면 C도 순위에 듦(A 4.0 > C 3.0)");
        assertEquals(3, db.rank(c, StatCategory.KILLS, 2));
        assertEquals(1, db.top(StatCategory.KILLS, 1, 2).size(), "limit 적용");
    }

    @Test
    void gameHistoryAndDetail() throws Exception {
        for (int i = 0; i < 5; i++) {
            db.recordGame(new GameRecord(0, 1000L * i, 2, 60 + i, "게임" + i, i == 4,
                    List.of(new GamePlayerRecord(a, "A", 0, i, 1, 2, 50, false, false),
                            new GamePlayerRecord(b, "B", 1, 0, 0, 1, 60, true, true))));
        }
        assertEquals(5, db.gameCount(a));
        List<PlayerGame> page1 = db.recentGames(a, 0, 3);
        List<PlayerGame> page2 = db.recentGames(a, 3, 3);
        assertEquals(3, page1.size());
        assertEquals(2, page2.size());
        assertEquals("게임4", page1.get(0).result(), "최근 판이 먼저");
        assertTrue(page1.get(0).draw());
        assertEquals(4, page1.get(0).me().kills());
        assertEquals(2, page1.get(0).placementOutOf(), "팀전은 팀 수 기준");

        GameRecord detail = db.game(page1.get(0).gameId()).orElseThrow();
        assertEquals(2, detail.players().size());
        assertEquals(b, detail.players().get(0).id(), "순위 순 정렬");
        assertTrue(detail.players().get(0).mvp());
        assertTrue(detail.teamGame());
        assertTrue(db.game(9999).isEmpty());
    }

    @Test
    void reopenKeepsData() throws Exception {
        db.recordGame(new GameRecord(0, 1, 0, 1, "", false, List.of(rec(a, "A", 1, 0, 1, true))));
        db.close();
        db = StatsDatabase.open(new File(dir, "stats.db"));
        assertEquals(1, db.player(a).orElseThrow().wins());
    }
}
