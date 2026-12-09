package kr.fhmc.battleroyale.stats;

/** 전적 목록의 한 줄: 판 정보 + 그 판에서 내 기록 */
public record PlayerGame(long gameId, long endedAt, int teamCount, int durationSeconds, int playerCount,
                         String result, boolean draw, GamePlayerRecord me) {

    public boolean teamGame() {
        return teamCount > 0;
    }

    /** 순위의 분모(팀전은 팀 수, 개인전은 인원) */
    public int placementOutOf() {
        return teamGame() ? teamCount : playerCount;
    }
}
