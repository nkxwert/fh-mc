package kr.fhmc.battleroyale.world;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnPlannerTest {

    @Test
    void 무작위_좌표는_범위_안() {
        SpawnPlanner planner = new SpawnPlanner(new Random(42), 100, -50, 200);
        for (int i = 0; i < 10_000; i++) {
            SpawnPlanner.Point p = planner.randomPoint();
            assertTrue(p.x() >= -100 && p.x() <= 300, "x 범위 벗어남: " + p);
            assertTrue(p.z() >= -250 && p.z() <= 150, "z 범위 벗어남: " + p);
        }
    }

    @Test
    void 최소_거리_검사() {
        List<SpawnPlanner.Point> accepted = List.of(new SpawnPlanner.Point(0, 0));
        assertFalse(SpawnPlanner.farEnough(accepted, new SpawnPlanner.Point(60, 80), 101)); // 거리 100
        assertTrue(SpawnPlanner.farEnough(accepted, new SpawnPlanner.Point(60, 80), 100));
        assertTrue(SpawnPlanner.farEnough(List.of(), new SpawnPlanner.Point(0, 0), 1000));
    }

    @Test
    void 뽑은_자리들은_서로_최소_거리_이상() {
        SpawnPlanner planner = new SpawnPlanner(new Random(7), 0, 0, 476);
        List<SpawnPlanner.Point> accepted = new ArrayList<>();
        int tries = 0;
        while (accepted.size() < 16 && tries++ < 100_000) {
            SpawnPlanner.Point p = planner.randomPoint();
            if (SpawnPlanner.farEnough(accepted, p, 150)) {
                accepted.add(p);
            }
        }
        assertTrue(accepted.size() == 16, "1000x1000 맵에 16명은 150블록 간격으로 배치 가능해야 함");
        for (int i = 0; i < accepted.size(); i++) {
            for (int j = i + 1; j < accepted.size(); j++) {
                double dx = accepted.get(i).x() - accepted.get(j).x();
                double dz = accepted.get(i).z() - accepted.get(j).z();
                assertTrue(Math.sqrt(dx * dx + dz * dz) >= 150);
            }
        }
    }
}
