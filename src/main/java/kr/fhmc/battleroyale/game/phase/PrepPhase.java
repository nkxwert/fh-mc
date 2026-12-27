package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 광물 시간: 랜덤 TP 후 서바이벌로 자원을 모읍니다. PvP는 금지됩니다. 팀전이면 팀원끼리 같은 곳에서 시작합니다. */
public final class PrepPhase extends GamePhase {

    private final World world;
    private final Map<UUID, Location> spawns;

    public PrepPhase(GameManager game, World world, Map<UUID, Location> spawns) {
        super(game, game.round().prepSeconds());
        this.world = world;
        this.spawns = Map.copyOf(spawns);
    }

    @Override
    public GameState state() {
        return GameState.PREP;
    }

    @Override
    public void enter() {
        int prepSeconds = game.round().prepSeconds();
        world.setGameRule(GameRules.PVP, false);

        for (Participant participant : game.participants()) {
            Player player = Bukkit.getPlayer(participant.id());
            Location spawn = spawns.get(participant.id());
            if (player == null || spawn == null) {
                continue;
            }
            place(player, participant, spawn, prepSeconds);
        }
        // 참가자가 아닌 접속자(로딩 중 접속 등)는 관전
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (game.participant(player.getUniqueId()) == null) {
                game.makeSpectator(player);
            }
        }
        if (!game.round().mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.PREP)) {
            Messages.broadcast("<green>경기 준비 중입니다. 잠시 후 PvP가 시작됩니다.");
            return;
        }
        String mode = game.isTeamGame() ? "팀전, " : "";
        Messages.broadcast("<green>게임 시작!</green> 광물 시간 <white><time></white> 동안 자원을 모으세요. <dark_gray>(<mode>참가자 <count>명)",
                ph("time", TimeFormat.korean(prepSeconds)), ph("mode", mode), ph("count", game.participants().size()));
    }

    void place(Player player, Participant participant, Location spawn, int prepSeconds) {
        game.prepare(player);
        int life = participant.deaths();
        UUID id = participant.id();
        game.freeze(id, COUNTDOWN + 2);
        player.teleportAsync(spawn).whenComplete((arrived, error) -> {
            if (game.participant(id) != participant || !game.state().isRunning()) return;
            if (!participant.alive() || participant.deaths() != life || !player.isOnline() || player.isDead()) {
                game.unfreeze(id);
                return;
            }
            if (error != null || !Boolean.TRUE.equals(arrived) || !Worlds.same(player.getWorld(), world)) {
                game.unfreeze(id);
                game.eliminate(participant, null, "시작 지점 이동 실패");
                if (game.state().isRunning()) game.makeSpectator(player);
                return;
            }
            game.equip(player);
            if (game.phase() == this) countdown(player, participant, prepSeconds);
        });
    }

    @Override
    public void exit() {
        // 준비 단계를 건너뛰거나 이동이 늦어져도 전투 중에는 묶이지 않는다.
        spawns.keySet().forEach(game::unfreeze);
    }

    private static final int COUNTDOWN = 3;

    /** 3, 2, 1 → 시작! */
    private void countdown(Player player, Participant participant, int prepSeconds) {
        int life = participant.deaths();
        game.freeze(participant.id(), COUNTDOWN);
        for (int i = 0; i <= COUNTDOWN; i++) {
            int left = COUNTDOWN - i;
            Bukkit.getScheduler().runTaskLater(game.plugin(), () -> {
                if (!player.isOnline() || game.phase() != this || !participant.alive() || participant.deaths() != life) {
                    return;
                }
                if (left > 0) {
                    Messages.title(player, "<yellow><bold>" + left + "</bold>", "<gray>잠시 후 출발합니다");
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
                    return;
                }
                game.unfreeze(participant.id());
                if (!game.round().mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.PREP)) return;
                String sub = participant.team() >= 0
                        ? "<gray><time> 동안 PvP 금지 · 당신은 <team>입니다"
                        : "<gray><time> 동안 PvP가 금지됩니다";
                Messages.title(player, "<green><bold>광물 시간 시작!</bold>", sub,
                        ph("time", TimeFormat.korean(prepSeconds)),
                        ph("team", participant.team() >= 0 ? game.teams().label(participant.team()) : net.kyori.adventure.text.Component.empty()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }, i * 20L);
        }
    }

    @Override
    protected void onSecond(int remaining) {
        if (remaining < totalSeconds() && isAnnounceSecond(remaining)) {
            Messages.broadcast("<yellow>킬타임까지 <white><time></white> 남았습니다.", ph("time", TimeFormat.korean(remaining)));
            if (remaining <= 5) {
                world.getPlayers().forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f));
            }
        }
    }

    @Override
    protected void onTimeUp() {
        game.transition(new KillPhase(game, world));
    }
}
