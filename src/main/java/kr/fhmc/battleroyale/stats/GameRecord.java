package kr.fhmc.battleroyale.stats;

import java.util.List;

/**
 * 한 판의 기록.
 *
 * @param id              저장 전에는 0
 * @param endedAt         끝난 시각(epoch 밀리초)
 * @param teamCount       팀전 시작 팀 수(개인전은 0)
 * @param durationSeconds 판 길이
 * @param result          결과 문구(예: "1팀 승리", "Steve 승리", "무승부: 시간 초과")
 */
public record GameRecord(long id, long endedAt, int teamCount, int durationSeconds, String result, boolean draw,
                         List<GamePlayerRecord> players) {

    public GameRecord {
        players = List.copyOf(players);
    }

    public boolean teamGame() {
        return teamCount > 0;
    }
}
