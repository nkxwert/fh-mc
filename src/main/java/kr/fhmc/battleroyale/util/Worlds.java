package kr.fhmc.battleroyale.util;

import org.bukkit.World;

/** 월드 비교 도우미 */
public final class Worlds {

    private Worlds() {
    }

    /**
     * 같은 월드인지 비교합니다.
     * 26.x부터 게임 월드는 기본 월드 폴더 안의 차원(dimensions/...)으로 만들어져 월드 UID가 같을 수 있고,
     * {@link World#equals}는 UID로 비교하므로 로비와 게임 월드를 같은 월드로 착각합니다.
     * 그래서 차원마다 고유한 키(예: minecraft:br_game_123)로 비교합니다.
     */
    public static boolean same(World a, World b) {
        if (a == b) {
            return true;
        }
        return a != null && b != null && a.getKey().equals(b.getKey());
    }
}
