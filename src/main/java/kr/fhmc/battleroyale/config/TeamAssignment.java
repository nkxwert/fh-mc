package kr.fhmc.battleroyale.config;

/** 팀 배정 방식 */
public enum TeamAssignment {
    AUTO("자동 배정"),
    MANUAL("수동 배정");

    private final String displayName;

    TeamAssignment(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
