package kr.fhmc.battleroyale.game;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** 팀전: 생존자가 남은 팀이 하나가 되면 그 팀 전원이 승리합니다. */
public final class TeamWinCondition implements WinCondition {

    @Override
    public Optional<WinResult> check(Collection<Participant> participants, int initialTeams) {
        Set<Integer> aliveTeams = participants.stream()
                .filter(Participant::alive)
                .map(Participant::team)
                .collect(Collectors.toSet());
        if (aliveTeams.isEmpty()) {
            return Optional.of(WinResult.draw("생존자가 없습니다"));
        }
        // 한 팀만으로 시작한 테스트 게임은 전멸하거나 시간이 끝날 때까지 계속합니다.
        if (initialTeams >= 2 && aliveTeams.size() == 1) {
            int team = aliveTeams.iterator().next();
            List<java.util.UUID> members = participants.stream()
                    .filter(p -> p.team() == team)
                    .map(Participant::id)
                    .toList();
            return Optional.of(WinResult.teamWin(team, members));
        }
        return Optional.empty();
    }
}
