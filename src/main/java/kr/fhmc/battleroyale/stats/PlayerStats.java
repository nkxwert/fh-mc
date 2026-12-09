package kr.fhmc.battleroyale.stats;

import java.util.UUID;

/** 플레이어 누적 전적 */
public record PlayerStats(UUID id, String name, int wins, int kills, int deaths, int games, int bestKills) {

    /** 킬 / 데스(데스가 0이면 1로 계산) */
    public double kd() {
        return (double) kills / Math.max(deaths, 1);
    }

    /** 승률(0~100) */
    public double winRate() {
        return games == 0 ? 0 : wins * 100.0 / games;
    }

    public static PlayerStats empty(UUID id, String name) {
        return new PlayerStats(id, name, 0, 0, 0, 0, 0);
    }
}
