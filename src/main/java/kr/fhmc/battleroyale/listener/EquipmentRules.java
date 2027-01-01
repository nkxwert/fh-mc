package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.config.ModeRules.Flag;
import kr.fhmc.battleroyale.game.GameManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.Material;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.PlayerInventory;

public final class EquipmentRules implements Listener {
    private final GameManager game;
    private record Guard(int tick, int slot, boolean spent) {}
    private final Map<UUID, Guard> guards = new HashMap<>();
    private final SwordMotion motion;
    public EquipmentRules(GameManager game) {
        this.game = game;
        this.motion = new SwordMotion(game);
    }

    @EventHandler public void disable(org.bukkit.event.server.PluginDisableEvent e) {
        if (e.getPlugin() == game.plugin()) Bukkit.getOnlinePlayers().forEach(motion::stop);
    }

    private boolean enabled(Player p, Flag flag) {
        return game.state().isRunning() && game.round().mode().on(flag)
                && game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld());
    }

    @EventHandler(ignoreCancelled=true)
    public void swap(PlayerSwapHandItemsEvent e) {
        if (enabled(e.getPlayer(), Flag.NO_OFFHAND)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled=true)
    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getSlot() == 40 && e.getClickedInventory() instanceof PlayerInventory) {
            // 이미 든 아이템은 꺼낼 수 있지만 교환이나 새 장착은 금지한다.
            InventoryAction action = e.getAction();
            if (action != null && switch (action) {
                case PICKUP_ALL, PICKUP_HALF, PICKUP_ONE, PICKUP_SOME,
                     MOVE_TO_OTHER_INVENTORY, DROP_ALL_SLOT, DROP_ONE_SLOT -> true;
                default -> false;
            }) return;
        } else if (e.getClick() != ClickType.SWAP_OFFHAND
                && !(e.isShiftClick() && e.getView().getType() == InventoryType.CRAFTING
                    && e.getCurrentItem() != null && e.getCurrentItem().getType() == Material.SHIELD)) return;
        if (enabled(p, Flag.NO_OFFHAND)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled=true)
    public void drag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && enabled(p, Flag.NO_OFFHAND)) {
            for (int raw : e.getRawSlots()) {
                if (e.getView().getInventory(raw) instanceof PlayerInventory && e.getView().convertSlot(raw) == 40) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void use(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.OFF_HAND && enabled(e.getPlayer(), Flag.NO_OFFHAND))
            e.setCancelled(true);
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void guard(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick()
                || e.useItemInHand() == Event.Result.DENY || !e.getMaterial().name().endsWith("_SWORD")) return;
        Player p = e.getPlayer();
        if (!enabled(p, Flag.BLOCK_HIT) || game.isPaused() || game.isFrozen(p.getUniqueId())) return;
        if (!p.isSneaking() && e.getClickedBlock() != null && e.getClickedBlock().getType().asBlockType().isInteractable()) return;
        int now = Bukkit.getCurrentTick();
        Guard old = guards.get(p.getUniqueId());
        if (old != null && now - old.tick() < 10) return;
        guards.put(p.getUniqueId(), new Guard(now, p.getInventory().getHeldItemSlot(), false));
        motion.start(p);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void changeSlot(PlayerItemHeldEvent e) {
        if (e.getPreviousSlot() == e.getNewSlot()) return;
        motion.stop(e.getPlayer());
        // 재사용 대기 시간은 유지하고 남은 방어만 해제한다.
        guards.computeIfPresent(e.getPlayer().getUniqueId(),
                (id, g) -> g.spent() ? g : new Guard(g.tick(), g.slot(), true));
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGHEST)
    public void defend(EntityDamageByEntityEvent e) {
        if (e.getCause() != DamageCause.ENTITY_ATTACK || !(e.getEntity() instanceof Player p)) return;
        Guard g = guards.get(p.getUniqueId());
        if (g == null || g.spent() || Bukkit.getCurrentTick() - g.tick() >= 5 || e.getDamage() <= 0
                || !enabled(p, Flag.BLOCK_HIT) || game.isPaused()
                || p.getInventory().getHeldItemSlot() != g.slot()
                || !p.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD")) return;
        var here = p.getLocation();
        var delta = e.getDamager().getLocation().toVector().subtract(here.toVector()).setY(0);
        if (here.getDirection().dot(delta) <= 0) return;
        guards.put(p.getUniqueId(), new Guard(g.tick(), g.slot(), true));
        e.setDamage(e.getDamage() * .5);
        p.playSound(here, Sound.ITEM_SHIELD_BLOCK, .7f, 1.35f);
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void inventory(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) motion.stop(p);
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void handSwap(PlayerSwapHandItemsEvent e) {
        if (!motion.running(e.getPlayer()) || enabled(e.getPlayer(), Flag.NO_OFFHAND)) return;
        if (e.getOffHandItem() != null) {
            var item = e.getOffHandItem();
            motion.dropped(e.getPlayer(),item);
            e.setOffHandItem(item);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void drop(PlayerDropItemEvent e) {
        if (!motion.running(e.getPlayer())) return;
        var item = e.getItemDrop().getItemStack();
        motion.dropped(e.getPlayer(), item);
        e.getItemDrop().setItemStack(item);
    }

    @EventHandler public void quit(PlayerQuitEvent e) { motion.stop(e.getPlayer()); guards.remove(e.getPlayer().getUniqueId()); }
    @EventHandler(priority=EventPriority.LOWEST) public void death(PlayerDeathEvent e) {
        if (motion.running(e.getPlayer())) for (var item : e.getDrops()) motion.dropped(e.getPlayer(), item);
        motion.stop(e.getPlayer());
        guards.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler public void changed(PlayerChangedWorldEvent e) { motion.stop(e.getPlayer()); guards.remove(e.getPlayer().getUniqueId()); }

    @EventHandler(ignoreCancelled=true)
    public void wear(PlayerItemDamageEvent e) {
        if (enabled(e.getPlayer(), Flag.UNLIMITED_DURABILITY)) e.setCancelled(true);
    }

    // 같은 재질 검의 기본 피해에서 1을 뺀 값으로 조정한다. 치명타와 충전 배율은 유지한다.
    static double axeScale(Material type) {
        return switch (type) {
            case WOODEN_AXE, GOLDEN_AXE -> 3.0 / 7;
            case STONE_AXE, COPPER_AXE -> 4.0 / 9;
            case IRON_AXE -> 5.0 / 9;
            case DIAMOND_AXE -> 6.0 / 9;
            case NETHERITE_AXE -> 7.0 / 10;
            default -> 1;
        };
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void attack(EntityDamageByEntityEvent e) {
        if (e.getCause() != DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player p)
                || !enabled(p, Flag.WEAK_AXES)) return;
        double scale = axeScale(p.getInventory().getItemInMainHand().getType());
        if (scale != 1) e.setDamage(e.getDamage() * scale);
    }
}
