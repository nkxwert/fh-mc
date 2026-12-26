package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.ModeRules;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Paper가 보관하는 인벤토리를 관전과 부활 초기화에서 지우지 않도록 표시한다. */
final class DeathRetention {
    private final Set<UUID> pending = new HashSet<>();

    void onDeath(PlayerDeathEvent event, ModeRules mode) {
        if (!mode.keepInventory()) return;
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        pending.add(event.getPlayer().getUniqueId());
    }

    boolean pending(UUID id) { return pending.contains(id); }
    boolean consume(UUID id) { return pending.remove(id); }
    void clear() { pending.clear(); }
}
