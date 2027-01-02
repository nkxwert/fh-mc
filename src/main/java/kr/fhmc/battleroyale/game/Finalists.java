package kr.fhmc.battleroyale.game;

import java.util.*;

/** 같은 틱에 마지막 후보가 전부 탈락한 경우에만 사용한다. */
final class Finalists {
    private record Score(List<UUID> ids, int team, int kills, double damage) {}

    static WinResult decide(Collection<Participant> participants, boolean teams) {
        int last = participants.stream().mapToInt(Participant::outTick).max().orElseThrow();
        Map<Object,List<Participant>> groups = new HashMap<>();
        for (Participant p : participants)
            groups.computeIfAbsent(teams ? p.team() : p.id(), ignored -> new ArrayList<>()).add(p);
        Score best = groups.values().stream()
                .filter(group -> group.stream().anyMatch(p -> p.outTick() == last))
                .map(group -> new Score(group.stream().map(Participant::id).sorted().toList(),
                        teams ? group.getFirst().team() : -1,
                        group.stream().mapToInt(Participant::kills).sum(),
                        group.stream().mapToDouble(Participant::damageDealt).sum()))
                .max(Comparator.comparingInt(Score::kills).thenComparingDouble(Score::damage)
                        .thenComparing(s -> s.ids().getFirst())).orElseThrow();
        return new WinResult(best.ids(), "동시 탈락 판정", best.team());
    }
}
