package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 무기 스왑(특수 규칙 메뉴): 26.2부터 핫바를 바꾸면 공격 쿨다운이 처음부터 다시 차서 창 스왑(바꾼 직후 공격)이 약해졌습니다.
 * 허용하면 바꾼 직후 잠깐 공격 속도를 크게 올려 쿨다운이 바로 다 차게 합니다. 범위: 끔 / 창만 / 모든 무기
 */
public final class SwapListener implements Listener {

    private static final NamespacedKey KEY = new NamespacedKey("fhbr", "swap_boost");
    /** 공격 속도 보너스가 유지되는 시간(틱) */
    private static final long BOOST_TICKS = 5;

    private final Map<UUID, BukkitTask> pending = new HashMap<>();

    private final GameManager game;
    private final Plugin plugin;

    public SwapListener(GameManager game, Plugin plugin) {
        this.game = game;
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        if (allowed(event.getPlayer().getInventory().getItem(event.getNewSlot()))) {
            boost(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (allowed(event.getMainHandItem())) {
            boost(event.getPlayer());
        }
    }

    /** 이번 판 스왑 범위에 맞는지(창만이면 바꿔 든 아이템이 창일 때만) */
    private boolean allowed(ItemStack item) {
        if (!game.state().isRunning()) return false;
        var round = game.round();
        if (round == null) return false;
        return switch (round.swapMode()) {
            case OFF -> false;
            case ALL -> true;
            case SPEAR -> item != null && item.getType().name().endsWith("_SPEAR");
        };
    }

    private void boost(Player player) {
        if (!game.worlds().isGameWorld(player.getWorld())) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (speed == null || (speed.getBaseValue() >= 1024 && !pending.containsKey(player.getUniqueId()))) {
            return;
        }
        if (speed.getModifier(KEY) == null) {
            speed.addTransientModifier(new AttributeModifier(KEY, 1024, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
        BukkitTask old = pending.put(player.getUniqueId(),
                Bukkit.getScheduler().runTaskLater(plugin, () -> remove(player), BOOST_TICKS));
        if (old != null) {
            old.cancel();
        }
    }

    private void remove(Player player) {
        pending.remove(player.getUniqueId());
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (speed != null) {
            speed.removeModifier(KEY);
        }
    }
}
