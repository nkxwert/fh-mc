package kr.fhmc.battleroyale.config;

/** 개인전 / 팀전 */
public enum TeamMode {
    SOLO("개인전"),
    TEAM("팀전");

    private final String displayName;

    TeamMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
