package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.game.WinResult;
import kr.fhmc.battleroyale.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameRules;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 종료: 승리 연출을 보여준 뒤 로비로 돌아갑니다. */
public final class EndPhase extends GamePhase {

    private final World world;
    private final WinResult result;

    public EndPhase(GameManager game, World world, WinResult result) {
        super(game, game.round().endSeconds());
        this.world = world;
        this.result = result;
    }

    @Override
    public GameState state() {
        return GameState.END;
    }

    public WinResult result() {
        return result;
    }

    @Override
    public void enter() {
        world.setGameRule(GameRules.PVP, false);
        if (result.isDraw()) {
            Messages.broadcast("<gray>게임이 <white>무승부</white>로 끝났습니다. <dark_gray>(<reason>)", ph("reason", result.reason()));
            Bukkit.getOnlinePlayers().forEach(p ->
                    Messages.title(p, "<gray><bold>무승부</bold>", "<dark_gray><reason>", ph("reason", result.reason())));
            return;
        }
        List<String> names = new ArrayList<>();
        for (UUID id : result.winners()) {
            Participant p = game.participant(id);
            names.add(p != null ? p.name() : "?");
        }
        String winnerNames = String.join(", ", names);
        int kills = result.winners().stream().map(game::participant)
                .mapToInt(p -> p == null ? 0 : p.kills()).sum();
        boolean team = result.team() >= 0;
        Component label = team ? game.teams().label(result.team()) : Component.text(winnerNames, NamedTextColor.GOLD);
        if (team) {
            Messages.broadcast("<gold><bold>🏆</bold></gold> <team> 승리! <white><names></white> <dark_gray>(팀 처치 <kills>)",
                    ph("team", label), ph("names", winnerNames), ph("kills", kills));
        } else {
            Messages.broadcast("<gold><bold>🏆 <name></bold></gold> 님이 승리했습니다! <dark_gray>(처치 <kills>)",
                    ph("name", winnerNames), ph("kills", kills));
        }
        gatherSpectators();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (result.winners().contains(player.getUniqueId())) {
                Messages.title(player, "<gold><bold>승리!</bold>", result.reason().equals("동시 탈락 판정") ? "<yellow>동시 탈락 판정 승리" : game.round().mode().killRace() ? "<yellow>최다 킬 승리!" : team ? "<yellow>우리 팀이 마지막까지 살아남았습니다" : "<yellow>마지막 생존자입니다");
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            } else {
                Messages.title(player, "<label>", team ? "<gray>승리!" : "<gray>님이 승리했습니다", ph("label", label));
            }
        }
    }

    @Override
    protected void onSecond(int remaining) {
        // 승리자 주변에 폭죽(종료 단계에서는 모든 피해가 막혀 있습니다)
        if (!game.round().endFireworks()) {
            return;
        }
        for (UUID id : result.winners()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && Worlds.same(player.getWorld(), world)) {
                world.spawn(player.getLocation().add(0, 1, 0), Firework.class, firework -> {
                    var meta = firework.getFireworkMeta();
                    meta.addEffect(FireworkEffect.builder()
                            .with(FireworkEffect.Type.BALL_LARGE)
                            .withColor(Color.ORANGE, Color.YELLOW, Color.RED)
                            .withFade(Color.WHITE)
                            .flicker(true)
                            .build());
                    meta.setPower(1);
                    firework.setFireworkMeta(meta);
                });
            }
        }
        if (remaining == 3) {
            Messages.broadcast("<gray>잠시 후 로비로 이동합니다.");
        }
    }

    /** 관전자를 승리자 근처로 모아 승리 장면을 함께 보게 합니다. */
    private void gatherSpectators() {
        Player winner = null;
        for (UUID id : result.winners()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && Worlds.same(p.getWorld(), world) && p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                winner = p;
                break;
            }
        }
        if (winner == null) {
            return;
        }
        org.bukkit.Location base = winner.getLocation();
        for (Player player : world.getPlayers()) {
            if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR && !result.winners().contains(player.getUniqueId())) {
                // 승리자를 바라보도록 6블록 떨어진 높은 곳에 둡니다.
                double angle = Math.random() * Math.PI * 2;
                org.bukkit.Location spot = base.clone().add(Math.cos(angle) * 6, 3, Math.sin(angle) * 6);
                spot.setDirection(base.toVector().add(new org.bukkit.util.Vector(0, 1, 0)).subtract(spot.toVector()));
                player.teleportAsync(spot);
            }
        }
    }

    @Override
    protected void onTimeUp() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Messages.title(player, "<gray>로비로 돌아갑니다", "");
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1f);
        }
        game.returnToLobby();
    }
}
