package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.World;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import kr.fhmc.battleroyale.util.Worlds;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** 전투 관련: 광물 시간 PvP 금지, 사망 시 탈락·관전, 포탈 차단 */
public final class CombatListener implements Listener {

    private final GameManager game;

    public CombatListener(GameManager game) {
        this.game = game;
    }

    /** 킬타임 진행 중에만 플레이어끼리의 피해를 허용합니다(게임룰 PvP와 이중 안전장치). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !game.worlds().isGameWorld(victim.getWorld())) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        if (game.state() != GameState.KILL || game.isPaused()) {
            event.setCancelled(true);
            return;
        }
        // 팀전 아군 공격 차단
        if (game.isTeamGame() && !game.round().friendlyFire()
                && game.teams().sameTeam(attacker.getUniqueId(), victim.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void trackDamage(EntityDamageByEntityEvent event) {
        if (game.state() != GameState.KILL || game.isPaused() || !(event.getEntity() instanceof Player victim)
                || !game.worlds().isGameWorld(victim.getWorld()) || !game.round().mode().survival()) return;
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) return;
        var source = game.participant(attacker.getUniqueId());
        var target = game.participant(victim.getUniqueId());
        if (source == null || target == null || !target.alive()
                || (game.isTeamGame() && source.team() == target.team())) return;
        source.recordDamage(Math.min(victim.getHealth(), event.getFinalDamage()));
    }

    /** 종료 연출 중에는 모든 피해를 막습니다(폭죽 등). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && game.state() == GameState.END) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        game.handleDeath(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        game.handleRespawn(event);
    }

    @EventHandler
    public void afterRespawn(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent event) {
        game.afterRespawn(event.getPlayer());
    }

    /** 게임 월드의 포탈: 지옥 허용이면 그 판 전용 지옥과 1:8로 잇고, 아니면(엔드 포함) 막습니다. */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        Location to = portalTarget(event.getFrom(), event.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL);
        if (to != null) {
            event.setTo(to);
        } else if (game.worlds().isGameWorld(event.getFrom().getWorld())) {
            event.setCancelled(true);
            Messages.send(event.getPlayer(), "<red>게임 중에는 다른 차원으로 이동할 수 없습니다.");
        }
    }

    /** 아이템·몹도 같은 규칙(다른 서버 지옥으로 새어 나가지 않게) */
    @EventHandler(ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        Location to = portalTarget(event.getFrom(), event.getPortalType() == PortalType.NETHER);
        if (to != null) {
            event.setTo(to);
        } else if (game.worlds().isGameWorld(event.getFrom().getWorld())) {
            event.setCancelled(true);
        }
    }

    /** 게임 지상 ↔ 게임 지옥 대상 위치. 해당 없으면 null */
    private Location portalTarget(Location from, boolean netherPortal) {
        World over = game.worlds().current();
        World hell = game.worlds().nether();
        if (!netherPortal || over == null || hell == null) {
            return null;
        }
        if (Worlds.same(from.getWorld(), over)) {
            return new Location(hell, from.getX() / 8, Math.min(from.getY(), 120), from.getZ() / 8, from.getYaw(), from.getPitch());
        }
        if (Worlds.same(from.getWorld(), hell)) {
            return new Location(over, from.getX() * 8, from.getY(), from.getZ() * 8, from.getYaw(), from.getPitch());
        }
        return null;
    }

    private static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
