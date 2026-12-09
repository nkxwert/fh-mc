package kr.fhmc.battleroyale.game;

import java.util.Collection;
import java.util.Optional;

/**
 * 승리 판정 방식. 개인전은 {@link SoloWinCondition}, 팀전은 3단계에서 추가됩니다.
 */
public interface WinCondition {

    /**
     * @param participants 이번 판 참가자 전체
     * @param initialCount 시작 인원(1명으로 테스트하는 경우를 구분하기 위해 사용)
     * @return 게임이 끝났으면 결과, 아니면 빈 값
     */
    Optional<WinResult> check(Collection<Participant> participants, int initialCount);
}
