package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;

/**
 * 게임 단계 하나(LOBBY/PREP/KILL/END).
 * GameManager가 일시정지가 아닐 때 매초 {@link #tick()}을 호출합니다.
 */
public abstract class GamePhase {

    protected final GameManager game;
    private int totalSeconds;

    public final void setRemaining(int seconds) {
        if (this instanceof KillPhase && game.round().mode().survival()) return;
        if (state() != GameState.KILL || seconds < 0 || seconds > 86400)
            throw new IllegalArgumentException("킬타임은 0~86400초로 설정하세요.");
        remaining = seconds;
        totalSeconds = seconds;
    }
    private int remaining;

    /** @param totalSeconds 단계 길이(초). 0이면 시간 제한 없음(로비). */
    protected GamePhase(GameManager game, int totalSeconds) {
        this.game = game;
        this.totalSeconds = totalSeconds;
        this.remaining = totalSeconds;
    }

    public abstract GameState state();

    /** 단계 시작 */
    public void enter() {
    }

    /** 단계 종료(다음 단계로 넘어가기 직전) */
    public void exit() {
    }

    public void onPause() {
    }

    public void onResume() {
    }

    /** 매초 호출: 남은 시간을 먼저 보여준 뒤 1초 줄입니다. */
    public final void tick() {
        onSecond(remaining);
        if (totalSeconds <= 0 || game.phase() != this) {
            return; // 시간 제한이 없거나, onSecond 도중 다른 단계로 넘어간 경우
        }
        remaining--;
        if (remaining <= 0) {
            onTimeUp();
        }
    }

    /** 매초 실행할 내용. remaining은 이번 초 기준 남은 시간입니다. */
    protected void onSecond(int remaining) {
    }

    /** 시간이 다 됐을 때 */
    protected void onTimeUp() {
    }

    public int remaining() {
        return remaining;
    }

    public int totalSeconds() {
        return totalSeconds;
    }

    /** 공지할 만한 남은 시간인지(5분, 1분, 30초, 10초, 5초 이하) */
    protected static boolean isAnnounceSecond(int remaining) {
        return remaining == 300 || remaining == 60 || remaining == 30 || remaining == 10 || (remaining > 0 && remaining <= 5);
    }
}
