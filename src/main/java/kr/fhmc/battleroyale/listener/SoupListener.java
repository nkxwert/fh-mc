package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import java.util.*;

public final class SoupListener implements Listener {
    private final GameManager game;
    private final Map<UUID,Integer> used=new HashMap<>();
    private final Map<UUID,Location> safe=new HashMap<>();
    public SoupListener(GameManager game) { this.game=game; }
    private boolean enabled(Player p,Flag flag) {
        return game.state().isRunning() && game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld())
                && game.round().mode().on(flag);
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void use(PlayerInteractEvent e) {
        Player p=e.getPlayer();
        if(e.useItemInHand()==Event.Result.DENY || !e.getAction().isRightClick() || e.getMaterial()!=Material.MUSHROOM_STEW || !enabled(p,Flag.INSTANT)) return;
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

    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e) {
        Player p=e.getPlayer();
        if(!enabled(p,Flag.NO_CRAWL)) return;
        if(p.getPose()==Pose.SWIMMING && !p.isInWater()) {
            Location back=safe.get(p.getUniqueId());
            if(back!=null && back.getWorld()==p.getWorld() && back.distanceSquared(e.getFrom())<16
                    && back.getBlock().isPassable() && back.clone().add(0,1,0).getBlock().isPassable()) e.setTo(back);
            else e.setCancelled(true);
        } else if(e.hasChangedBlock() && p.getPose()==Pose.STANDING) safe.put(p.getUniqueId(),e.getFrom());
    }

    @EventHandler public void changed(PlayerChangedWorldEvent e) { clear(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { clear(e.getPlayer()); }
    private void clear(Player p) { safe.remove(p.getUniqueId()); used.remove(p.getUniqueId()); }
}
