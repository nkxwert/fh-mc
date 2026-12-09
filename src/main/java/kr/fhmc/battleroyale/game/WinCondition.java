package kr.fhmc.battleroyale.game;

import java.util.Collection;
import java.util.Optional;

/**
 * 승리 판정 방식. 개인전은 {@link SoloWinCondition}, 팀전은 {@link TeamWinCondition}.
 */
public interface WinCondition {

    /**
     * @param participants 이번 판 참가자 전체
     * @param initialCount 시작 인원(개인전) 또는 시작 팀 수(팀전). 혼자/한 팀으로 테스트하는 경우를 구분합니다.
     * @return 게임이 끝났으면 결과, 아니면 빈 값
     */
    Optional<WinResult> check(Collection<Participant> participants, int initialCount);
}
