package kr.fhmc.battleroyale.game;

/** 게임 진행 상태. LOBBY → PREP → KILL → END → LOBBY 순서로 돕니다. */
public enum GameState {
    LOBBY("대기", "<white>"),
    PREP("광물 시간", "<green>"),
    KILL("킬타임", "<red>"),
    END("종료", "<light_purple>");

    private final String displayName;
    private final String color;

    GameState(String displayName, String color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String displayName() {
        return displayName;
    }

    /** MiniMessage 색상 태그(예: "<red>") */
    public String color() {
        return color;
    }

    /** 실제로 게임이 진행 중인(생존 경쟁 중인) 상태인지 */
    public boolean isRunning() {
        return this == PREP || this == KILL;
    }
}
