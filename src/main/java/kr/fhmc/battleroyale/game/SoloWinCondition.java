package kr.fhmc.battleroyale.game;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 개인전: 마지막 1인이 승리합니다. */
public final class SoloWinCondition implements WinCondition {

    @Override
    public Optional<WinResult> check(Collection<Participant> participants, int initialCount) {
        List<Participant> alive = participants.stream().filter(Participant::alive).toList();
        if (alive.isEmpty()) {
            return Optional.of(WinResult.draw("생존자가 없습니다"));
        }
        // 혼자 시작한 테스트 게임은 그 사람이 죽을 때까지(또는 시간이 끝날 때까지) 계속합니다.
        if (initialCount >= 2 && alive.size() == 1) {
            return Optional.of(WinResult.win(alive.getFirst().id()));
        }
        return Optional.empty();
    }
}
