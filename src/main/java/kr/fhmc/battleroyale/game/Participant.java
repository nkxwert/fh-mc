package kr.fhmc.battleroyale.game;

import java.util.UUID;

/** 한 판에 참가한 플레이어의 상태 */
public final class Participant {

    private final UUID id;
    private final String name;
    private boolean alive = true;
    private int kills;
    private boolean online = true;
    private int offlineSeconds;
    /** 팀 번호(0부터). 개인전이면 -1 */
    private final int team;

    public Participant(UUID id, String name) {
        this(id, name, -1);
    }

    public Participant(UUID id, String name, int team) {
        this.id = id;
        this.name = name;
        this.team = team;
    }

    public int team() { return team; }

    public UUID id() { return id; }
    public String name() { return name; }
    public boolean alive() { return alive; }
    public int kills() { return kills; }
    public boolean online() { return online; }
    public int offlineSeconds() { return offlineSeconds; }

    public void eliminate() {
        alive = false;
    }

    /** 관리자 부활 */
    public void revive() {
        alive = true;
        offlineSeconds = 0;
    }

    public void addKill() {
        kills++;
    }

    public void markOffline() {
        online = false;
        offlineSeconds = 0;
    }

    public void markOnline() {
        online = true;
        offlineSeconds = 0;
    }

    /** 오프라인 시간을 처음부터 다시 셉니다(킬타임 시작 시). */
    public void resetOfflineTimer() {
        offlineSeconds = 0;
    }

    /** 오프라인 시간 1초 증가 후 누적 시간을 돌려줍니다. */
    public int tickOffline() {
        return ++offlineSeconds;
    }
}
