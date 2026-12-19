package kr.fhmc.battleroyale.craft;

import java.util.*;

final class AbilityClock {
    record Key(UUID owner, String recipe, int slot) {}
    private final Map<Key, Long> until = new HashMap<>();
    private long tick;

    void tick() { tick++; }
    void reset() { until.clear(); tick = 0; }
    int seconds(Key key) {
        return (int) ((Math.max(0, until.getOrDefault(key, 0L) - tick) + 19) / 20);
    }

    boolean activate(Key key, Ability rule, int roll) {
        if (seconds(key) > 0 || roll < 0 || roll >= rule.chance()) return false;
        until.put(key, tick + rule.cooldown() * 20L);
        return true;
    }
}
