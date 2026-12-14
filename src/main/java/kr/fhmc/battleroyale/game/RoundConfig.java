package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.SwapMode;
import kr.fhmc.battleroyale.config.TeamMode;

import java.util.List;
import java.util.Set;

/**
 * 한 판 동안 고정되는 설정 사본.
 * 게임 시작 시점에 만들어지므로, 진행 중에 GUI로 설정을 바꿔도 다음 판부터 적용됩니다.
 */
public record RoundConfig(int prepSeconds, int killSeconds, int endSeconds, int reconnectSeconds, int returnSeconds,
                          double borderStartSize, List<BorderPhase> borderPhases,
                          double borderBaseDamage, int borderWarningDistance, int borderWarningSeconds, boolean borderOutsideAlert,
                          TeamMode teamMode, boolean teamChat, boolean friendlyFire,
                          Set<String> modifiers, double attackSpeed, double furnaceSpeed, int randomEventSeconds,
                          boolean topEnabled, boolean topInKill, int topCooldown, int topMaxUses,
                          double oreDropMultiplier, SwapMode swapMode) {

    public RoundConfig {
        borderPhases = List.copyOf(borderPhases);
        modifiers = Set.copyOf(modifiers);
    }

    public static RoundConfig of(GameSettings s) {
        return new RoundConfig(s.prepSeconds(), s.killSeconds(), s.endSeconds(), s.reconnectSeconds(), s.returnSeconds(),
                s.borderStartSize(), s.borderPhases(),
                s.borderBaseDamage(), s.borderWarningDistance(), s.borderWarningSeconds(), s.borderOutsideAlert(),
                s.teamMode(), s.teamChat(), s.friendlyFire(),
                s.enabledModifiers(), s.attackSpeed(), s.furnaceSpeed(), s.randomEventSeconds(),
                s.topEnabled(), s.topInKill(), s.topCooldown(), s.topMaxUses(),
                s.oreDropMultiplier(), s.swapMode());
    }

    public boolean isTeamGame() {
        return teamMode == TeamMode.TEAM;
    }
}
