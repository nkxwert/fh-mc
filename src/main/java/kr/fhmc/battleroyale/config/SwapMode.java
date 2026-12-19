package kr.fhmc.battleroyale.config;

/** 무기 스왑 허용 범위: 무기를 바꾼 직후 공격 쿨다운 없이 풀 대미지로 칠 수 있는지 */
public enum SwapMode {
    OFF("끔 (바닐라)"),
    SPEAR("창만"),
    ALL("모든 무기");

    private final String displayName;

    SwapMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static SwapMode parse(String value, SwapMode fallback) {
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
