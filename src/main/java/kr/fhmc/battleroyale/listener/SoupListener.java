package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import java.util.*;

public final class SoupListener implements Listener {
    private final GameManager game;
    private final Map<UUID,Integer> used=new HashMap<>();
    public SoupListener(GameManager game) { this.game=game; }
    private boolean enabled(Player p,Flag flag) {
        return game.state().isRunning() && game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld())
                && game.round().mode().on(flag);
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void use(PlayerInteractEvent e) {
        Player p=e.getPlayer();
        if(e.useItemInHand()==Event.Result.DENY || !e.getAction().isRightClick() || e.getMaterial()!=Material.MUSHROOM_STEW || !enabled(p,Flag.INSTANT)) return;
        if(e.getHand()==org.bukkit.inventory.EquipmentSlot.OFF_HAND && game.round().mode().on(Flag.NO_OFFHAND)) {
            e.setCancelled(true);
            return;
        }
        if(!p.isSneaking() && e.getClickedBlock()!=null && e.getClickedBlock().getType()==Material.CHEST) return;
        e.setCancelled(true);
        if(game.isPaused() || game.isFrozen(p.getUniqueId()) || p.isDead()) return;
        double current=p.getHealth();
        double after=Math.min(current+game.round().mode().heal(),p.getAttribute(Attribute.MAX_HEALTH).getValue());
        if(after<=current || Objects.equals(used.get(p.getUniqueId()),Bukkit.getCurrentTick())) return;
        p.setHealth(after);
        used.put(p.getUniqueId(),Bukkit.getCurrentTick());
        p.getInventory().setItem(e.getHand(),game.round().mode().on(Flag.DISCARD)?null:ItemStack.of(Material.BOWL));
        p.playSound(p.getLocation(),Sound.ENTITY_GENERIC_DRINK,.5f,1.3f);
    }

    @EventHandler public void hunger(FoodLevelChangeEvent e) {
        if(e.getEntity() instanceof Player p && enabled(p,Flag.NO_HUNGER)) e.setCancelled(true);
    }

    // 수영과 엎드리기는 같은 자세다. 물가에서는 자세가 늦게 바뀌어도 이동을 허용한다.
    private static boolean wet(Block block) {
        return block.isLiquid() || block.getType() == Material.BUBBLE_COLUMN
                || (block.getBlockData() instanceof Waterlogged data && data.isWaterlogged());
    }

    private static boolean lowCeiling(Location loc) {
        Block head = loc.getWorld().getBlockAt(loc.getBlockX(), Location.locToBlock(loc.getY() + 1.49), loc.getBlockZ());
        Material type = head.getType();
        if (type.isAir() || Tag.LEAVES.isTagged(type) || Tag.LOGS.isTagged(type)) return false;
        return !head.isPassable() && !wet(head);
    }

    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (p.getPose() != Pose.SWIMMING || p.isSwimming() || p.isInWater() || e instanceof PlayerTeleportEvent) return;
        Location from = e.getFrom(), to = e.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        if (!enabled(p, Flag.NO_CRAWL) || wet(from.getBlock()) || wet(to.getBlock())) return;
        // 이미 끼인 경우에는 어느 쪽으로든 빠져나갈 수 있어야 한다.
        if (lowCeiling(to) && !lowCeiling(from)) e.setCancelled(true);
    }

    // 자신의 머리 위에 다락문을 닫아서 엎드리는 동작은 블록 조작 단계에서 막는다.
    @EventHandler(ignoreCancelled=true) public void closeTrapdoor(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || block == null
                || !Tag.TRAPDOORS.isTagged(block.getType())) return;
        Player p = e.getPlayer();
        if (p.isSwimming() || p.isInWater() || !enabled(p, Flag.NO_CRAWL)) return;
        if (!(block.getBlockData() instanceof TrapDoor door) || !door.isOpen()
                || door.isWaterlogged() || door.getHalf() != Bisected.Half.BOTTOM) return;
        Location feet = p.getLocation();
        if (block.getX() == feet.getBlockX() && block.getZ() == feet.getBlockZ()
                && block.getY() == feet.getBlockY() + 1 && !wet(feet.getBlock()))
            e.setUseInteractedBlock(Event.Result.DENY);
    }

    @EventHandler public void changed(PlayerChangedWorldEvent e) { clear(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { clear(e.getPlayer()); }
    private void clear(Player p) { used.remove(p.getUniqueId()); }
}
