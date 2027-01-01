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
import org.bukkit.event.entity.EntityPoseChangeEvent;
import org.bukkit.block.BlockFace;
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

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST);

    // 자세 변경 이벤트는 취소할 수 없다. 다음 틱의 실제 자세와 수영 상태를 확인한다.
    @EventHandler public void pose(EntityPoseChangeEvent e) {
        if (e.getPose() != Pose.SWIMMING || !(e.getEntity() instanceof Player p)
                || !enabled(p, Flag.NO_CRAWL)) return;
        Bukkit.getScheduler().runTask(game.plugin(), () -> correctCrawl(p));
    }

    private void correctCrawl(Player p) {
        if (!p.isOnline() || p.isDead() || p.isSwimming() || p.isInWater()
                || p.getPose() != Pose.SWIMMING || !enabled(p, Flag.NO_CRAWL)) return;
        Location at = p.getLocation();
        Block feet = at.getBlock();
        Block head = feet.getRelative(BlockFace.UP);
        if (wet(feet) || wet(head) || Tag.LEAVES.isTagged(head.getType()) || Tag.LOGS.isTagged(head.getType())) return;
        if (feet.isPassable() && head.isPassable()) {
            p.setPose(Pose.STANDING, false);
            return;
        }
        // 다락문, 피스톤 등에 눌리면 벽을 통과하지 않고 바로 인접한 안전한 칸으로만 빠진다.
        Location escape = null;
        for (BlockFace side : SIDES) {
            int x = feet.getX() + side.getModX(), z = feet.getZ() + side.getModZ();
            if (!at.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
            Block next = feet.getRelative(side);
            Block above = next.getRelative(BlockFace.UP);
            Material floor = next.getRelative(BlockFace.DOWN).getType();
            if (!floor.isSolid() || floor == Material.MAGMA_BLOCK || floor == Material.CACTUS
                    || floor == Material.CAMPFIRE || floor == Material.SOUL_CAMPFIRE
                    || !next.getType().isAir() || !above.getType().isAir()) continue;
            Location target = new Location(at.getWorld(), x+.5, feet.getY(), z+.5, at.getYaw(), at.getPitch());
            if (at.getWorld().getWorldBorder().isInside(target)
                    && (escape == null || target.distanceSquared(at) < escape.distanceSquared(at))) escape = target;
        }
        if (escape != null && p.teleport(escape)) p.setPose(Pose.STANDING, false);
    }

    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (p.getPose() != Pose.SWIMMING || p.isSwimming() || p.isInWater() || e instanceof PlayerTeleportEvent) return;
        Location from = e.getFrom(), to = e.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        if (!enabled(p, Flag.NO_CRAWL) || wet(from.getBlock()) || wet(to.getBlock())) return;
        // 이미 끼인 경우에는 어느 쪽으로든 빠져나갈 수 있어야 한다.
        if (!lowCeiling(to)) return;
        if (!lowCeiling(from)) e.setCancelled(true);
        else Bukkit.getScheduler().runTask(game.plugin(), () -> correctCrawl(p));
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
        if (Math.abs(block.getX() + .5 - feet.getX()) < .8 && Math.abs(block.getZ() + .5 - feet.getZ()) < .8
                && block.getY() == feet.getBlockY() + 1 && !wet(feet.getBlock()))
            e.setUseInteractedBlock(Event.Result.DENY);
    }

    @EventHandler public void changed(PlayerChangedWorldEvent e) { clear(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { clear(e.getPlayer()); }
    private void clear(Player p) { used.remove(p.getUniqueId()); }
}
