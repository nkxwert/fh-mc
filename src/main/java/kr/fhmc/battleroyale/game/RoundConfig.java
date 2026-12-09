package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.config.GameSettings;

import java.util.List;

/**
 * 한 판 동안 고정되는 설정 사본.
 * 게임 시작 시점에 만들어지므로, 진행 중에 GUI로 설정을 바꿔도 다음 판부터 적용됩니다.
 */
public record RoundConfig(int prepSeconds, int killSeconds, int endSeconds, int reconnectSeconds,
                          double borderStartSize, List<BorderPhase> borderPhases) {

    public RoundConfig {
        borderPhases = List.copyOf(borderPhases);
    }

    public static RoundConfig of(GameSettings s) {
        return new RoundConfig(s.prepSeconds(), s.killSeconds(), s.endSeconds(), s.reconnectSeconds(),
                s.borderStartSize(), s.borderPhases());
    }
}
