package kr.fhmc.battleroyale.game;

import java.util.List;
import java.util.UUID;

/**
 * 게임 결과.
 *
 * @param winners 승리자 목록(비어 있으면 무승부)
 * @param reason  종료 사유(무승부일 때 표시)
 */
public record WinResult(List<UUID> winners, String reason) {

    public WinResult {
        winners = List.copyOf(winners);
    }

    public static WinResult win(UUID winner) {
        return new WinResult(List.of(winner), "마지막 생존자");
    }

    public static WinResult draw(String reason) {
        return new WinResult(List.of(), reason);
    }

    public boolean isDraw() {
        return winners.isEmpty();
    }
}
