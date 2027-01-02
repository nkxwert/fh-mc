package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TeamAssignment;
import kr.fhmc.battleroyale.config.TeamColor;
import kr.fhmc.battleroyale.config.TeamMode;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 4. 팀 설정 */
public final class TeamMenu extends Menu {

    static final NumberSpec COUNT = NumberSpec.integer(2, GameSettings.MAX_TEAMS, 1, 4);
    static final NumberSpec SIZE = NumberSpec.integer(1, 1000, 1, 5);

    public TeamMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>팀 설정";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        set(4, ItemBuilder.of(Material.WHITE_BANNER).name("<gold>팀 설정")
                .lore("현재: <white>" + s.teamMode().displayName()
                                + (s.teamMode() == TeamMode.TEAM ? " · " + s.teamCount() + "팀 × " + s.teamSize() + "명" : ""),
                        "", "<gray>팀원은 같은 위치에서 시작하고,", s.mode().killRace() ? "<gray>팀 합산 킬로 순위를 정합니다." : "<gray>마지막까지 남은 팀이 승리합니다.").build());

        cycleButton(10, Material.SHIELD, "게임 방식", List.of(), TeamMode.values(), s::teamMode, s::setTeamMode, TeamMode::displayName);
        numberButton(11, Material.WHITE_BANNER, "팀 수", List.of("팀전에서 만들 팀의 수"),
                COUNT, s::teamCount, v -> s.setTeamCount((int) v), v -> (int) v + "팀");
        numberButton(12, Material.PLAYER_HEAD, "팀 인원", List.of("한 팀의 최대 인원",
                        "<dark_gray>최대 참가 인원: " + s.teamCount() * s.teamSize() + "명"),
                SIZE, s::teamSize, v -> s.setTeamSize((int) v), v -> (int) v + "명");
        cycleButton(13, Material.HOPPER, "배정 방식", List.of("자동: 시작할 때 인원을 고르게 나눔", "수동: 관리자가 직접 배정"),
                TeamAssignment.values(), s::teamAssignment, s::setTeamAssignment, TeamAssignment::displayName);
        toggleButton(14, Material.OAK_SIGN, "팀 채팅", List.of("팀원끼리만 보이는 채팅"), s::teamChat, s::setTeamChat);
        toggleButton(15, Material.GOLDEN_SWORD, "아군 공격", List.of("같은 팀끼리 피해를 줄 수 있는지"), s::friendlyFire, s::setFriendlyFire);

        List<String> colorLore = new ArrayList<>();
        for (int i = 0; i < s.teamCount(); i++) {
            TeamColor color = s.teamColors().get(i);
            colorLore.add(color.tag() + "■<gray> " + (i + 1) + "팀: " + color.displayName());
        }
        colorLore.add("");
        colorLore.add("<white>클릭</white>: 팀 색 편집");
        set(16, ItemBuilder.of(Material.RED_WOOL).name("<gold>팀 색").lore(colorLore).build(), click -> {
            playClick();
            menus.open(new TeamColorMenu(menus, viewer));
        });

        set(22, ItemBuilder.of(Material.PLAYER_HEAD).name("<gold>팀 배정")
                .lore("접속 중인 플레이어를 원하는 팀에 넣습니다.", "배정하지 않은 인원은 시작할 때 자동으로 채웁니다.", "",
                        "<white>클릭</white>: 열기").build(), click -> {
            playClick();
            menus.open(new TeamAssignMenu(menus, viewer));
        });
        backButton(27, () -> new MainMenu(menus, viewer));
    }
}
