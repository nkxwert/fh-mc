package kr.fhmc.battleroyale.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 팀 배정 계산(서버 없이 테스트 가능).
 * 1) 수동으로 정해 둔 배정을 먼저 적용하고(정원이 차면 다른 팀으로),
 * 2) 나머지는 섞은 뒤 인원이 가장 적은 팀부터 채웁니다.
 */
public final class TeamAssigner {

    private TeamAssigner() {
    }

    /**
     * @param players     참가자
     * @param preassigned 수동 배정(플레이어 → 팀 번호 0부터). 없으면 빈 맵
     * @param teamCount   팀 수
     * @param teamSize    팀당 최대 인원
     * @return 팀 번호별 멤버 목록(크기 = teamCount)
     * @throws IllegalArgumentException 참가자가 팀 수 × 팀 인원보다 많으면
     */
    public static List<List<UUID>> assign(List<UUID> players, Map<UUID, Integer> preassigned,
                                          int teamCount, int teamSize, Random random) {
        if (players.size() > teamCount * teamSize) {
            throw new IllegalArgumentException("참가자(" + players.size() + "명)가 팀 정원(" + teamCount + "팀 × "
                    + teamSize + "명 = " + teamCount * teamSize + "명)보다 많습니다.");
        }
        List<List<UUID>> teams = new ArrayList<>();
        for (int i = 0; i < teamCount; i++) {
            teams.add(new ArrayList<>());
        }
        List<UUID> rest = new ArrayList<>();
        for (UUID id : players) {
            Integer team = preassigned.get(id);
            if (team != null && team >= 0 && team < teamCount && teams.get(team).size() < teamSize) {
                teams.get(team).add(id);
            } else {
                rest.add(id);
            }
        }
        Collections.shuffle(rest, random);
        for (UUID id : rest) {
            List<UUID> smallest = teams.stream()
                    .filter(t -> t.size() < teamSize)
                    .min(Comparator.comparingInt(List::size))
                    .orElseThrow();
            smallest.add(id);
        }
        return teams;
    }
}
