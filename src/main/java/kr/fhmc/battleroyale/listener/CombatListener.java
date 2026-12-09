package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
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

    /** 킬타임이 아니면 플레이어끼리의 피해를 막습니다(게임룰 PvP와 이중 안전장치). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !game.worlds().isGameWorld(victim.getWorld())) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        if (game.state() != GameState.KILL) {
            event.setCancelled(true);
            return;
        }
        // 팀전 아군 공격 차단
        if (game.isTeamGame() && !game.round().friendlyFire()
                && game.teams().sameTeam(attacker.getUniqueId(), victim.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** 종료 연출 중에는 모든 피해를 막습니다(폭죽 등). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && game.state() == GameState.END) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        game.handleDeath(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        game.handleRespawn(event);
    }

    /** 게임 월드에서는 네더/엔드 포탈을 쓸 수 없습니다. */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (game.worlds().isGameWorld(event.getFrom().getWorld())) {
            event.setCancelled(true);
            Messages.send(event.getPlayer(), "<red>게임 중에는 다른 차원으로 이동할 수 없습니다.");
        }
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
