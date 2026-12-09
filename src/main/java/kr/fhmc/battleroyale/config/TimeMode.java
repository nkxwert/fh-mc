package kr.fhmc.battleroyale.config;

import org.bukkit.GameRules;
import org.bukkit.World;

/** 게임 월드 시간대 설정 */
public enum TimeMode {
    DAY("낮 고정", 1000L, false),
    NOON("정오 고정", 6000L, false),
    NIGHT("밤 고정", 18000L, false),
    CYCLE("시간 흐름", 0L, true);

    private final String displayName;
    private final long time;
    private final boolean cycle;

    TimeMode(String displayName, long time, boolean cycle) {
        this.displayName = displayName;
        this.time = time;
        this.cycle = cycle;
    }

    public String displayName() {
        return displayName;
    }

    public void apply(World world) {
        world.setGameRule(GameRules.ADVANCE_TIME, cycle);
        world.setTime(time);
    }

    public static TimeMode parse(String value, TimeMode fallback) {
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
