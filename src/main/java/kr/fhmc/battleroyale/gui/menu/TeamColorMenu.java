package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TeamColor;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** 팀별 색 고르기. 다른 팀이 쓰던 색을 고르면 두 팀의 색이 서로 바뀝니다. */
public final class TeamColorMenu extends Menu {

    public TeamColorMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>팀 색";
    }

    @Override
    protected int rows() {
        return 5;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        set(4, ItemBuilder.of(Material.PAINTING).name("<gold>팀 색")
                .lore("팀을 눌러 색을 바꾸세요.", "다른 팀이 쓰던 색을 고르면 서로 맞바뀝니다.").build());
        TeamColor[] all = TeamColor.values();
        for (int i = 0; i < s.teamCount(); i++) {
            TeamColor color = s.teamColors().get(i);
            int team = i;
            set(9 + i, ItemBuilder.of(color.wool()).amount(i + 1)
                    .name(color.tag() + (i + 1) + "팀 <gray>(" + color.displayName() + ")")
                    .lore("<white>좌클릭</white> 다음 색  <white>우클릭</white> 이전 색").build(), click -> {
                int current = color.ordinal();
                int next;
                if (click.isLeftClick()) {
                    next = (current + 1) % all.length;
                } else if (click.isRightClick()) {
                    next = (current - 1 + all.length) % all.length;
                } else {
                    return;
                }
                settings().setTeamColor(team, all[next]);
                playClick();
            });
        }
        backButton(36, () -> new TeamMenu(menus, viewer));
    }
}
