package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Worlds;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** 대기: 모두 로비에서 모험 모드로 기다립니다. 관리자가 시작할 때까지 시간 제한이 없습니다. */
public final class LobbyPhase extends GamePhase {

    public LobbyPhase(GameManager game) {
        super(game, 0);
    }

    @Override
    public GameState state() {
        return GameState.LOBBY;
    }

    /** 로비 대기 안내(액션바) */
    @Override
    protected void onSecond(int remaining) {
        int online = Bukkit.getOnlinePlayers().size();
        int min = game.settings().minPlayers();
        String text = game.isLoading() ? "<yellow>게임 맵을 준비하는 중..."
                : "<gray>대기 중 · 접속 <white>" + online + "명</white> / 최소 <white>" + min + "명"
                + (online >= min ? " <green>· 시작 가능" : "");
        Component component = Messages.mm(text);
        World lobby = game.settings().lobbyWorld();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Worlds.same(player.getWorld(), lobby)) {
                player.sendActionBar(component);
            }
        }
    }

    @Override
    public void enter() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            game.sendToLobby(player);
        }
    }
}
