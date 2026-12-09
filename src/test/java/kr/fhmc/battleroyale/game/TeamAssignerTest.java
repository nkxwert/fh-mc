package kr.fhmc.battleroyale.game;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamAssignerTest {

    private static List<UUID> players(int n) {
        List<UUID> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(UUID.randomUUID());
        }
        return list;
    }

    @Test
    void 자동_배정은_고르게() {
        List<List<UUID>> teams = TeamAssigner.assign(players(10), Map.of(), 4, 3, new Random(1));
        assertEquals(4, teams.size());
        int min = teams.stream().mapToInt(List::size).min().orElseThrow();
        int max = teams.stream().mapToInt(List::size).max().orElseThrow();
        assertTrue(max - min <= 1, "인원 차이는 1 이하");
        assertEquals(10, teams.stream().mapToInt(List::size).sum());
    }

    @Test
    void 수동_배정을_먼저_적용() {
        List<UUID> ps = players(4);
        List<List<UUID>> teams = TeamAssigner.assign(ps, Map.of(ps.get(0), 1, ps.get(1), 1), 2, 2, new Random(2));
        assertTrue(teams.get(1).containsAll(List.of(ps.get(0), ps.get(1))));
        assertEquals(2, teams.get(0).size());
    }

    @Test
    void 수동_배정_팀이_차면_다른_팀으로() {
        List<UUID> ps = players(3);
        List<List<UUID>> teams = TeamAssigner.assign(ps, Map.of(ps.get(0), 0, ps.get(1), 0, ps.get(2), 0), 2, 2, new Random(3));
        assertEquals(2, teams.get(0).size());
        assertEquals(1, teams.get(1).size());
    }

    @Test
    void 정원_초과면_오류() {
        assertThrows(IllegalArgumentException.class, () -> TeamAssigner.assign(players(5), Map.of(), 2, 2, new Random()));
    }
}
