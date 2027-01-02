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
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.scheduler.BukkitTask;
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

    // 이 리스너가 고정한 자세만 해제한다. 감시는 갇힌 참가자가 있을 때만 실행한다.
    private final Map<Player,Block> trapped = new HashMap<>();
    private BukkitTask watcher;

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void formed(BlockFormEvent e) {
        if (e.getNewState().getType() != Material.OBSIDIAN || !game.state().isRunning()
                || !game.round().mode().on(Flag.NO_CRAWL)) return;
        Block rock = e.getBlock();
        World world = rock.getWorld();
        if (!game.worlds().isGameWorld(world)) return;
        // BlockFormEvent 시점에는 아직 용암이다. 변경이 확정된 다음 틱에 검사한다.
        Bukkit.getScheduler().runTask(game.plugin(), () -> {
            if (!game.state().isRunning() || !game.worlds().isGameWorld(world)
                    || !world.isChunkLoaded(rock.getX() >> 4, rock.getZ() >> 4)
                    || rock.getType() != Material.OBSIDIAN) return;
            for (Player p : world.getNearbyPlayers(rock.getLocation().add(.5,.5,.5), 2.0)) {
                if (enabled(p, Flag.NO_CRAWL) && overlaps(p,rock)) hold(p,rock);
            }
        });
    }

    private static boolean overlaps(Player p, Block rock) {
        if (!p.isOnline() || p.isDead() || p.getWorld() != rock.getWorld()) return false;
        Location at = p.getLocation();
        // 엎드린 뒤의 작은 히트박스 대신 서 있을 때의 상체를 기준으로 검사한다.
        return Math.abs(at.getX() - (rock.getX()+.5)) < .8
                && Math.abs(at.getZ() - (rock.getZ()+.5)) < .8
                && rock.getY() > at.getY() && rock.getY() < at.getY()+1.8;
    }

    private void hold(Player p, Block rock) {
        if (trapped.containsKey(p) || p.hasFixedPose()) return;
        trapped.put(p,rock);
        p.setPose(Pose.STANDING,true);
        if (watcher == null) watcher = Bukkit.getScheduler().runTaskTimer(game.plugin(), () -> {
            for (var it = trapped.entrySet().iterator(); it.hasNext();) {
                var entry = it.next();
                Player player = entry.getKey();
                Block block = entry.getValue();
                if (overlaps(player,block) && enabled(player,Flag.NO_CRAWL)
                        && block.getType() == Material.OBSIDIAN) continue;
                it.remove();
                player.unsetFixedPose();
            }
            if (trapped.isEmpty()) {
                watcher.cancel();
                watcher = null;
            }
        },1L,1L);
    }

    private void release(Player p) {
        if (trapped.remove(p) != null) p.unsetFixedPose();
    }

    @EventHandler public void death(PlayerDeathEvent e) { release(e.getPlayer()); }

    @EventHandler public void disable(PluginDisableEvent e) {
        if (e.getPlugin() != game.plugin()) return;
        if (watcher != null) watcher.cancel();
        watcher = null;
        for (Player player : List.copyOf(trapped.keySet())) release(player);
    }

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST);

    // 자세 변경 이벤트는 취소할 수 없다. 다음 틱의 실제 자세와 수영 상태를 확인한다.
    @EventHandler public void pose(EntityPoseChangeEvent e) {
        if (e.getPose() != Pose.SWIMMING || !(e.getEntity() instanceof Player p)
                || !enabled(p, Flag.NO_CRAWL)) return;
        Bukkit.getScheduler().runTask(game.plugin(), () -> correctCrawl(p));
    }

    private void correctCrawl(Player p) {
        if (!p.isOnline() || p.isDead() || p.getPose() != Pose.SWIMMING
                || !enabled(p, Flag.NO_CRAWL) || trapped.containsKey(p) || p.hasFixedPose()) return;
        Location at = p.getLocation();
        Block feet = at.getBlock();
        Block head = feet.getRelative(BlockFace.UP);
        // 물속에서 이전부터 있던 흑요석 아래로 수영할 때는 자세를 고정하지 않는다.
        // 물이 남은 새 함정은 formed에서 실제 생성 위치와 겹침을 확인한다.
        if (p.isSwimming() || p.isInWater() || wet(feet) || wet(head)) return;
        if (head.getType() == Material.OBSIDIAN) {
            if (overlaps(p,head)) hold(p,head);
            return;
        }
        if (Tag.LEAVES.isTagged(head.getType()) || Tag.LOGS.isTagged(head.getType())) return;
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
        if (e instanceof PlayerTeleportEvent) return;
        Location from = e.getFrom(), to = e.getTo();
        Block rock = trapped.get(p);
        if (rock != null && rock.getType() == Material.OBSIDIAN && enabled(p, Flag.NO_CRAWL)) {
            if (TrapCollision.blocked(from,to,rock)) {
                Location safe = from.clone();
                safe.setYaw(to.getYaw());
                safe.setPitch(to.getPitch());
                e.setTo(safe);
            }
            return;
        }
        if (p.getPose() != Pose.SWIMMING || p.isSwimming() || p.isInWater()) return;
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        if (!enabled(p, Flag.NO_CRAWL) || wet(from.getBlock()) || wet(to.getBlock())) return;
        // 수영이 끝난 직후에도 자세가 한동안 SWIMMING일 수 있어 이동 패킷은 취소하지 않는다.
        Bukkit.getScheduler().runTask(game.plugin(), () -> correctCrawl(p));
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
    private void clear(Player p) { release(p); used.remove(p.getUniqueId()); }
}
