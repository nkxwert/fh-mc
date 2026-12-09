package kr.fhmc.battleroyale.stats;

import java.util.Locale;

/** 순위 종류 */
public enum StatCategory {
    WINS("wins", "승리", "wins > 0", "wins DESC, kills DESC, games ASC, name COLLATE NOCASE"),
    KILLS("kills", "킬", "kills > 0", "kills DESC, deaths ASC, name COLLATE NOCASE"),
    /** K/D는 판 수가 너무 적은 기록이 1등이 되지 않도록 최소 판 수 조건이 붙습니다. */
    KD("kd", "K/D", "games >= ? AND kills > 0", "CAST(kills AS REAL) / MAX(deaths, 1) DESC, kills DESC, name COLLATE NOCASE");

    private final String id;
    private final String displayName;
    /** SQL WHERE 조건(KD만 최소 판 수 매개변수 1개) */
    final String filter;
    /** SQL ORDER BY */
    final String order;

    StatCategory(String id, String displayName, String filter, String order) {
        this.id = id;
        this.displayName = displayName;
        this.filter = filter;
        this.order = order;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    boolean needsMinGames() {
        return this == KD;
    }

    /** 명령어 입력(승리/킬/KD 또는 영문 id)으로 찾습니다. */
    public static StatCategory parse(String input) {
        String s = input.trim().toLowerCase(Locale.ROOT).replace("/", "");
        for (StatCategory c : values()) {
            if (c.id.equals(s) || c.displayName.toLowerCase(Locale.ROOT).replace("/", "").equals(s)) {
                return c;
            }
        }
        return null;
    }
}
