package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;

/** 수치 규칙: 화로 속도(화로·용광로·훈연기 제련 시간 배율) */
public final class RulesListener implements Listener {

    private final GameManager game;

    public RulesListener(GameManager game) {
        this.game = game;
    }

    @EventHandler
    public void onSmelt(FurnaceStartSmeltEvent event) {
        if (!game.worlds().isGameWorld(event.getBlock().getWorld())) {
            return;
        }
        var round = game.round();
        if (round == null) {
            return;
        }
        double speed = round.furnaceSpeed();
        if (speed != 1.0) {
            event.setTotalCookTime(Math.max(1, (int) Math.round(event.getTotalCookTime() / speed)));
        }
    }
}
