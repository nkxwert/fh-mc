package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 메뉴 위쪽에 보여주는 현재 게임 상태 아이콘 */
final class StatusIcon {

    private StatusIcon() {
    }

    static ItemStack of(GameManager game) {
        GameState state = game.state();
        GameSettings s = game.settings();
        var mode = s.mode();
        List<String> lore = new ArrayList<>();
        if (state == GameState.LOBBY) {
            lore.add("상태: " + (game.isLoading() ? "<yellow>맵 준비 중..." : "<white>대기 중"));
            lore.add("접속자: <white>" + Bukkit.getOnlinePlayers().size() + "명 <dark_gray>(최소 " + s.minPlayers() + "명)");
        } else {
            lore.add("상태: " + state.color() + state.displayName() + (game.isPaused() ? " <yellow>(일시정지)" : ""));
            lore.add("남은 시간: <white>" + (game.phase().totalSeconds()==0?"무제한":TimeFormat.clock(game.phase().remaining())));
            lore.add("생존자: <white>" + game.aliveCount() + "<gray>/" + game.participants().size() + "명");
            World world = game.worlds().current();
            if (world != null) {
                lore.add("자기장: <white>" + (int) world.getWorldBorder().getSize());
            }
        }
        lore.add("");
        lore.add("<dark_gray>다음 판: " + (mode.soup()?"Soup PvP · ":"") + s.teamMode().displayName() + " · 맵 " + (mode.arena() ? "버섯 아레나 96" : s.mapSize())
                + (mode.survival() ? " · 최후 생존전 · 무제한" : mode.soup()?" · "+(mode.duration()==0?"무제한":TimeFormat.korean(mode.duration())):" · 광물 시간 " + TimeFormat.korean(s.prepSeconds())));
        return ItemBuilder.of(Material.NETHER_STAR).name("<gold>현재 상태").lore(lore).build();
    }
}
