package kr.fhmc.battleroyale.game;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 연속 처치: 마지막 처치 후 일정 시간 안에 다시 처치하면 이어집니다. */
public final class MultiKillTracker {

    /** 연속 처치로 인정하는 간격 */
    public static final long WINDOW_MILLIS = 30_000;

    private record Entry(int count, long last) {
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    /** 처치를 기록하고 현재 연속 처치 수를 돌려줍니다(첫 처치는 1). */
    public int register(UUID killer, long now) {
        Entry e = entries.get(killer);
        int count = e != null && now - e.last() <= WINDOW_MILLIS ? e.count() + 1 : 1;
        entries.put(killer, new Entry(count, now));
        return count;
    }

    public void clear() {
        entries.clear();
    }

    /** 연속 처치 이름(2 이상) */
    public static String label(int count) {
        return switch (count) {
            case 2 -> "더블 킬";
            case 3 -> "트리플 킬";
            case 4 -> "쿼드라 킬";
            default -> count + "연속 킬";
        };
    }
}
