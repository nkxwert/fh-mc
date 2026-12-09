package kr.fhmc.battleroyale.config;

import org.bukkit.GameRules;
import org.bukkit.World;

/** 게임 월드 날씨 설정 */
public enum WeatherMode {
    CLEAR("맑음 고정"),
    RAIN("비 고정"),
    THUNDER("뇌우 고정"),
    CYCLE("자연 변화");

    private final String displayName;

    WeatherMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public void apply(World world) {
        world.setGameRule(GameRules.ADVANCE_WEATHER, this == CYCLE);
        switch (this) {
            case CLEAR -> {
                world.setStorm(false);
                world.setThundering(false);
            }
            case RAIN -> {
                world.setStorm(true);
                world.setThundering(false);
            }
            case THUNDER -> {
                world.setStorm(true);
                world.setThundering(true);
            }
            case CYCLE -> {
                // 바닐라 날씨 순환에 맡깁니다.
            }
        }
    }

    public static WeatherMode parse(String value, WeatherMode fallback) {
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
