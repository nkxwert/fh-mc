package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.util.Permissions;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/** 로비 보호(피해·허기·블록 변경 차단)와 관리자 아이템 처리 */
public final class LobbyProtectionListener implements Listener {

    private final GameSettings settings;
    private final MenuManager menus;

    public LobbyProtectionListener(GameSettings settings, MenuManager menus) {
        this.settings = settings;
        this.menus = menus;
    }

    private boolean inLobby(World world) {
        return Worlds.same(world, settings.lobbyWorld());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && inLobby(player.getWorld())) {
            if (menus.game().isAliveParticipant(player)) {
                return; // 게임 중인 생존자는 로비에서도 보호하지 않음 → 죽으면 탈락
            }
            event.setCancelled(true);
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                player.teleport(settings.lobbySpawn());
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (inLobby(event.getEntity().getWorld())) {
            event.setCancelled(true);
            event.getEntity().setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (inLobby(event.getBlock().getWorld()) && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (inLobby(event.getBlock().getWorld()) && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (Items.isAdminStar(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onUseStar(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!Items.isAdminStar(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!Permissions.isAdmin(player)) {
            player.getInventory().remove(event.getItem());
            return;
        }
        menus.openMain(player);
    }
}
