package kr.fhmc.battleroyale.game;

import java.util.UUID;

/** 한 판에 참가한 플레이어의 상태 */
public final class Participant {

    private final UUID id;
    private final String name;
    private boolean alive = true;
    private int kills;
    private int outTick = Integer.MIN_VALUE;
    private double damageDealt;
    int outTick() { return outTick; }
    void outTick(int tick) { outTick = tick; }
    double damageDealt() { return damageDealt; }
    public void recordDamage(double amount) {
        if (amount > 0 && Double.isFinite(amount)) damageDealt += amount;
    }
    private boolean online = true;
    private int offlineSeconds;
    /** 탈락 횟수(부활 후 다시 탈락하면 2) */
    private int deaths;
    /** 마지막 탈락 시각(epoch 밀리초, 생존 중이면 -1) */
    private long eliminatedAt = -1;
    /** 개인전 순위(탈락 시점에 정해짐, 생존 중이면 0) */
    private int placement;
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

    public int deaths() { return deaths; }
    public long eliminatedAt() { return eliminatedAt; }
    public int placement() { return placement; }

    /**
     * 탈락 처리.
     *
     * @param placement 개인전 순위(탈락 직후 남은 인원 + 1)
     */
    public void eliminate(int placement, long now) {
        alive = false;
        deaths++;
        this.placement = placement;
        this.eliminatedAt = now;
    }

    /** 관리자 부활 */
    public void revive() {
        alive = true;
        outTick = Integer.MIN_VALUE;
        offlineSeconds = 0;
        placement = 0;
        eliminatedAt = -1;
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
