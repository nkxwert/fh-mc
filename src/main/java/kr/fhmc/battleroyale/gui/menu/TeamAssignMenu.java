package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TeamAssignment;
import kr.fhmc.battleroyale.config.TeamColor;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 수동 팀 배정: 접속자 머리를 눌러 팀을 바꿉니다. */
public final class TeamAssignMenu extends Menu {

    private static final int PER_PAGE = 45;
    private int page;

    public TeamAssignMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>팀 배정";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    public boolean liveRefresh() {
        return true;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (players.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);

        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= players.size()) {
                break;
            }
            Player target = players.get(index);
            Integer team = game().teams().manualTeam(target.getUniqueId());
            String current = team == null ? "<gray>미배정 (시작할 때 자동 배정)"
                    : s.teamColors().get(team).tag() + (team + 1) + "팀";
            set(i, ItemBuilder.of(PlayerHeads.of(target)).name("<white>" + target.getName())
                            .lore("현재: " + current, "", "<white>좌클릭</white>: 다음 팀  <white>우클릭</white>: 이전 팀",
                                    "<white><key:key.drop></white> 또는 <white>숫자키</white>: 배정 해제").build(),
                    click -> {
                        game().teams().setManualTeam(target.getUniqueId(), cycle(team, click, s.teamCount()));
                        playClick();
                        refreshSoon();
                    });
        }

        List<String> info = new ArrayList<>();
        for (int t = 0; t < s.teamCount(); t++) {
            TeamColor color = s.teamColors().get(t);
            int members = 0;
            for (Player p : players) {
                Integer team = game().teams().manualTeam(p.getUniqueId());
                if (team != null && team == t) {
                    members++;
                }
            }
            info.add(color.tag() + "■<gray> " + (t + 1) + "팀: <white>" + members + "/" + s.teamSize() + "명");
        }
        info.add("");
        info.add(s.teamAssignment() == TeamAssignment.MANUAL
                ? "<yellow>배정 방식: 수동" : "<yellow>배정 방식: 자동 <gray>(여기서 정한 배정은 그대로 지켜집니다)");
        info.add("<gray>미배정 인원은 시작할 때 인원이 적은 팀부터 채웁니다.");
        set(49, ItemBuilder.of(Material.WHITE_BANNER).name("<gold>팀 현황").lore(info).build());

        set(51, ItemBuilder.of(Material.LAVA_BUCKET).name("<red>배정 모두 해제").build(), click -> {
            game().teams().clearManual();
            playClick();
            refreshSoon();
        });
        if (page > 0) {
            set(48, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>이전 페이지").build(), click -> {
                page--;
                refreshSoon();
            });
        }
        if (page < pages - 1) {
            set(50, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>다음 페이지").build(), click -> {
                page++;
                refreshSoon();
            });
        }
        backButton(45, () -> new TeamMenu(menus, viewer));
    }

    private static Integer cycle(Integer team, ClickType click, int count) {
        if (click == ClickType.DROP || click == ClickType.CONTROL_DROP || click == ClickType.NUMBER_KEY) {
            return null;
        }
        // 미배정(-1) → 0 → 1 → … → count-1 → 미배정
        int current = team == null ? -1 : team;
        int next;
        if (click.isRightClick()) {
            next = current - 1 < -1 ? count - 1 : current - 1;
        } else {
            next = current + 1 >= count ? -1 : current + 1;
        }
        return next < 0 ? null : next;
    }
}
