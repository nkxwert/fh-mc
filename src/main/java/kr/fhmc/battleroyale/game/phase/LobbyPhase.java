package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import org.bukkit.Bukkit;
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

    @Override
    public void enter() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            game.sendToLobby(player);
        }
    }
}
