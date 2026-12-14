package kr.fhmc.battleroyale.modifier;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 창 스왑 허용: 26.2부터 핫바를 바꾸면 공격 쿨다운이 처음부터 다시 차서 창 스왑(바꾼 직후 공격)이 약해졌습니다.
 * 바꾼 직후 잠깐 공격 속도를 크게 올려 쿨다운이 바로 다 차게 합니다.
 */
public final class SpearSwapModifier extends Modifier {

    private static final NamespacedKey KEY = new NamespacedKey("fhbr", "swap_boost");
    /** 공격 속도 보너스가 유지되는 시간(틱) */
    private static final long BOOST_TICKS = 5;

    private final Map<UUID, BukkitTask> pending = new HashMap<>();

    @Override
    public String id() {
        return "spear_swap";
    }

    @Override
    public String displayName() {
        return "창 스왑 허용";
    }

    @Override
    public Material icon() {
        return Material.IRON_SPEAR;
    }

    @Override
    public List<String> description() {
        return List.of("무기를 바꾼 직후에도 쿨다운 없이 풀 대미지로 공격합니다.", "<dark_gray>(창 스왑, 무기 스왑 콤보 허용)");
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

    /** "창에만" 설정이면 바꿔 든 아이템이 창일 때만 */
    private boolean allowed(ItemStack item) {
        var round = game.round();
        if (round == null || !round.spearSwapOnly()) {
            return true;
        }
        return item != null && item.getType().name().endsWith("_SPEAR");
    }

    private void boost(Player player) {
        if (!isGameWorld(player.getWorld())) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (speed == null) {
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

    @Override
    public void onEnd() {
        pending.values().forEach(BukkitTask::cancel);
        pending.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
            if (speed != null) {
                speed.removeModifier(KEY);
            }
        }
    }
}
