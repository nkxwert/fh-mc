package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.SwapMode;
import kr.fhmc.battleroyale.config.TeamMode;

import kr.fhmc.battleroyale.config.ModeRules;
import static kr.fhmc.battleroyale.config.ModeRules.Flag.*;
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
                          double oreDropMultiplier, SwapMode swapMode, ModeRules mode, boolean endFireworks) {

    public RoundConfig {
        if (mode.survival()) {
            killSeconds = 0;
            var stages = new java.util.ArrayList<BorderPhase>();
            double size = borderStartSize;
            for (var stage : borderPhases) {
                if (stage.targetSize() >= size) continue;
                stages.add(stage);
                size = stage.targetSize();
            }
            if (size > 1)
                stages.add(new BorderPhase(0, 1, 30));
            borderPhases = stages;
        }
        borderPhases = List.copyOf(borderPhases);
        modifiers = Set.copyOf(modifiers);
    }

    public static RoundConfig of(GameSettings s) {
        ModeRules m=s.mode();
        var mods=new java.util.HashSet<>(s.enabledModifiers());
        if(m.on(NO_REGEN)) mods.add("no_regen");
        return new RoundConfig(m.on(PREP)?s.prepSeconds():4, m.soup()?m.duration():s.killSeconds(), s.endSeconds(), s.reconnectSeconds(), s.returnSeconds(),
                Math.min(m.mapSize(s.mapSize()), s.borderStartSize()),
                m.arena() ? s.borderPhases().stream().map(b -> new BorderPhase(b.waitSeconds(),
                        Math.min(96, b.targetSize()), b.shrinkSeconds())).toList() : s.borderPhases(),
                s.borderBaseDamage(), s.borderWarningDistance(), s.borderWarningSeconds(), s.borderOutsideAlert(),
                s.teamMode(), s.teamChat(), s.friendlyFire(),
                mods, m.on(RAPID)?1024:s.attackSpeed(), s.furnaceSpeed(), s.randomEventSeconds(),
                s.topEnabled(), s.topInKill(), s.topCooldown(), s.topMaxUses(),
                s.oreDropMultiplier(), m.on(RAPID)?SwapMode.ALL:s.swapMode(),m,s.endFireworks());
    }

    public boolean isTeamGame() {
        return teamMode == TeamMode.TEAM;
    }
}
