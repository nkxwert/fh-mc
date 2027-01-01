package kr.fhmc.battleroyale.listener;

import io.papermc.paper.datacomponent.item.BlocksAttacks;
import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static io.papermc.paper.datacomponent.DataComponentTypes.BLOCKS_ATTACKS;

/** Paper의 방어 모션만 사용한다. 실제 피해 계산은 EquipmentRules가 담당한다. */
final class SwordMotion {
    private record Active(int slot) {}
    private final Map<UUID, Active> active = new HashMap<>();
    private final GameManager game;

    SwordMotion(GameManager game) { this.game = game; }

    private static boolean temporary(ItemStack item) {
        var data = item.getData(BLOCKS_ATTACKS);
        return data != null && data.blockDelaySeconds() == 60f && data.damageReductions().isEmpty()
                && data.disableCooldownScale() == 0f;
    }

    boolean running(Player player) { return active.containsKey(player.getUniqueId()); }

    void start(Player player) {
        var inv = player.getInventory();
        ItemStack sword = inv.getItemInMainHand();
        if (!sword.getType().name().endsWith("_SWORD") || player.hasActiveItem()) return;
        if (sword.hasData(BLOCKS_ATTACKS)) return;
        var component = BlocksAttacks.blocksAttacks().blockDelaySeconds(60f)
                .damageReductions(List.of()).disableCooldownScale(0f).build();
        var motion = new Active(inv.getHeldItemSlot());
        sword.setData(BLOCKS_ATTACKS, component);
        inv.setItemInMainHand(sword);
        active.put(player.getUniqueId(), motion);
        try {
            player.updateInventory();
            player.startUsingItem(EquipmentSlot.HAND);
            Bukkit.getScheduler().runTaskLater(game.plugin(), () -> {
                if (active.get(player.getUniqueId()) == motion) stop(player);
            }, 5L);
        } catch (RuntimeException ex) {
            stop(player);
            throw ex;
        }
    }

    void stop(Player player) {
        Active motion = active.remove(player.getUniqueId());
        if (motion == null) return;
        var inv = player.getInventory();
        ItemStack current = inv.getItem(motion.slot());
        if (current == null || !temporary(current)) return;
        if (player.hasActiveItem() && player.getActiveItemHand() == EquipmentSlot.HAND
                && inv.getHeldItemSlot() == motion.slot()) player.clearActiveItem();
        current.resetData(BLOCKS_ATTACKS);
        inv.setItem(motion.slot(), current);
    }

    void dropped(Player player, ItemStack item) {
        var motion = active.get(player.getUniqueId());
        if (motion != null && temporary(item)) {
            item.resetData(BLOCKS_ATTACKS);
            stop(player);
        }
    }
}
