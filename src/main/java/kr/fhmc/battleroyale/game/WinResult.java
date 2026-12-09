package kr.fhmc.battleroyale.game;

import java.util.List;
import java.util.UUID;

/**
 * 게임 결과.
 *
 * @param winners 승리자 목록(비어 있으면 무승부)
 * @param reason  종료 사유(무승부일 때 표시)
 * @param team    승리 팀 번호(개인전이거나 무승부면 -1)
 */
public record WinResult(List<UUID> winners, String reason, int team) {

    public WinResult {
        winners = List.copyOf(winners);
    }

    public static WinResult win(UUID winner) {
        return new WinResult(List.of(winner), "마지막 생존자", -1);
    }

    public static WinResult teamWin(int team, List<UUID> members) {
        return new WinResult(members, "마지막 생존 팀", team);
    }

    public static WinResult draw(String reason) {
        return new WinResult(List.of(), reason, -1);
    }

    public boolean isDraw() {
        return winners.isEmpty();
    }
}
