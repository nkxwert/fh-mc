package kr.fhmc.battleroyale.stats;

import java.util.UUID;

/**
 * 한 판에서 한 플레이어의 기록.
 *
 * @param team            팀 번호(0부터, 개인전은 -1)
 * @param placement       순위(1 = 우승). 팀전은 팀 순위
 * @param survivedSeconds 게임 시작부터 탈락(또는 종료)까지 버틴 시간
 */
public record GamePlayerRecord(UUID id, String name, int team, int kills, int deaths, int placement,
                               int survivedSeconds, boolean won, boolean mvp) {

    public GamePlayerRecord withMvp(boolean value) {
        return new GamePlayerRecord(id, name, team, kills, deaths, placement, survivedSeconds, won, value);
    }
}
