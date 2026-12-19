package kr.fhmc.battleroyale.craft;

import java.util.*;

final class RoundLedger {
    private final Map<UUID, Map<String, Integer>> used = new HashMap<>();
    private final Map<UUID, Map<String, Long>> hints = new HashMap<>();
    private UUID round = UUID.randomUUID();

    void reset() {
        round = UUID.randomUUID();
        used.clear();
        hints.clear();
    }

    String token(Formula f) {
        return round + "_" + f.id();
    }

    int left(UUID player, Formula f) {
        return f.limit() - used.getOrDefault(player, Map.of()).getOrDefault(f.id(), 0);
    }

    boolean use(UUID player, Formula f) {
        if (left(player, f) <= 0) return false;
        used.computeIfAbsent(player, k -> new HashMap<>()).merge(f.id(), 1, Integer::sum);
        return true;
    }

    boolean suggest(UUID player, Formula f, boolean ready, long tick) {
        if (left(player, f) <= 0) return false;
        var times = hints.computeIfAbsent(player, k -> new HashMap<>());
        String key = f.id() + ready;
        if (tick < times.getOrDefault(key, 0L)) return false;
        times.put(key, tick + 200);
        return true;
    }
}
