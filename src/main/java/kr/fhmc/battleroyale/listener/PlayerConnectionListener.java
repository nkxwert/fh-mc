package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** 접속/퇴장 처리: 게임 중 접속하면 관전, 참가자가 나가면 재접속 대기 */
public final class PlayerConnectionListener implements Listener {

    private final GameManager game;

    public PlayerConnectionListener(GameManager game) {
        this.game = game;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        game.handleJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        game.handleQuit(event.getPlayer());
    }
}
