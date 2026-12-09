package kr.fhmc.battleroyale.stats;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 판 종료 요약: MVP와 처치 순위 계산 */
public final class MatchSummary {

    /** 처치 순위 정렬: 처치 많은 순 → 승리 → 오래 버틴 순 → 이름 */
    public static final Comparator<GamePlayerRecord> RANKING = Comparator
            .comparingInt(GamePlayerRecord::kills).reversed()
            .thenComparing(GamePlayerRecord::won, Comparator.reverseOrder())
            .thenComparing(Comparator.comparingInt(GamePlayerRecord::survivedSeconds).reversed())
            .thenComparing(GamePlayerRecord::name, String.CASE_INSENSITIVE_ORDER);

    private MatchSummary() {
    }

    /** MVP: 처치가 가장 많은 사람(같으면 승리자, 오래 버틴 사람 순) */
    public static Optional<UUID> mvp(List<GamePlayerRecord> players) {
        return players.stream().min(RANKING).map(GamePlayerRecord::id);
    }

    /** 처치 순위 상위 limit명(처치 0명은 제외) */
    public static List<GamePlayerRecord> killRanking(List<GamePlayerRecord> players, int limit) {
        return players.stream().filter(p -> p.kills() > 0).sorted(RANKING).limit(limit).toList();
    }

    /** MVP 표시를 붙인 목록 */
    public static List<GamePlayerRecord> markMvp(List<GamePlayerRecord> players) {
        UUID mvp = mvp(players).orElse(null);
        return players.stream().map(p -> p.withMvp(p.id().equals(mvp))).toList();
    }
}
