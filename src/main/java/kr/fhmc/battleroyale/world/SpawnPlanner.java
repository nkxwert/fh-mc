package kr.fhmc.battleroyale.world;

import java.util.List;
import java.util.Random;

/**
 * 랜덤 스폰 후보 좌표를 뽑고 거리 조건을 검사하는 순수 로직(서버 없이 테스트 가능).
 */
public final class SpawnPlanner {

    /** 블록 좌표(x, z) */
    public record Point(int x, int z) {
    }

    private final Random random;
    private final int centerX;
    private final int centerZ;
    private final int halfRange;

    /**
     * @param centerX   중심 x
     * @param centerZ   중심 z
     * @param halfRange 중심에서 각 방향으로 뽑을 최대 거리
     */
    public SpawnPlanner(Random random, int centerX, int centerZ, int halfRange) {
        this.random = random;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.halfRange = Math.max(0, halfRange);
    }

    /** 범위 안의 무작위 좌표 하나 */
    public Point randomPoint() {
        int x = centerX + random.nextInt(-halfRange, halfRange + 1);
        int z = centerZ + random.nextInt(-halfRange, halfRange + 1);
        return new Point(x, z);
    }

    /** 이미 정한 자리들과 모두 minDistance 이상 떨어져 있는지 */
    public static boolean farEnough(List<Point> accepted, Point candidate, double minDistance) {
        double min2 = minDistance * minDistance;
        for (Point p : accepted) {
            double dx = p.x() - candidate.x();
            double dz = p.z() - candidate.z();
            if (dx * dx + dz * dz < min2) {
                return false;
            }
        }
        return true;
    }
}
