package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.PlayerReset;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 광물 시간: 랜덤 TP 후 서바이벌로 자원을 모읍니다. PvP는 금지됩니다. */
public final class PrepPhase extends GamePhase {

    private final World world;
    private final List<Location> spawns;

    public PrepPhase(GameManager game, World world, List<Location> spawns) {
        super(game, game.round().prepSeconds());
        this.world = world;
        this.spawns = new ArrayList<>(spawns);
    }

    @Override
    public GameState state() {
        return GameState.PREP;
    }

    @Override
    public void enter() {
        GameSettings settings = game.settings();
        world.setGameRule(GameRules.PVP, false);
        Collections.shuffle(spawns);

        int index = 0;
        for (Participant participant : game.participants()) {
            Player player = Bukkit.getPlayer(participant.id());
            if (player == null) {
                continue;
            }
            Location spawn = spawns.get(index++ % spawns.size());
            PlayerReset.reset(player, GameMode.SURVIVAL);
            player.teleportAsync(spawn).thenRun(() -> {
                settings.kit().apply(player, game.round().prepSeconds());
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            });
            Messages.title(player, "<green><bold>광물 시간</bold>",
                    "<gray><time> 동안 PvP가 금지됩니다", ph("time", TimeFormat.korean(game.round().prepSeconds())));
        }
        // 참가자가 아닌 접속자(로딩 중 접속 등)는 관전
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (game.participant(player.getUniqueId()) == null) {
                game.makeSpectator(player);
            }
        }
        Messages.broadcast("<green>게임 시작!</green> 광물 시간 <white><time></white> 동안 자원을 모으세요. <dark_gray>(참가자 <count>명)",
                ph("time", TimeFormat.korean(game.round().prepSeconds())), ph("count", game.participants().size()));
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
