package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** 1. 게임 제어: 시작, 일시정지/재개, 다음 단계로, 강제 종료 */
public final class ControlMenu extends Menu {

    public ControlMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>게임 제어";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    public boolean liveRefresh() {
        return true;
    }

    @Override
    protected void draw() {
        GameManager game = game();
        GameState state = game.state();
        boolean loading = game.isLoading();
        set(4, StatusIcon.of(game));

        // 시작
        if (state == GameState.LOBBY && !loading) {
            int online = Bukkit.getOnlinePlayers().size();
            boolean enough = online >= settings().minPlayers();
            set(10, ItemBuilder.of(Material.LIME_CONCRETE).name("<green><bold>게임 시작")
                    .lore(settings().mode().arena()?"버섯 아레나 96×96에서 Soup PvP를 시작합니다.":settings().mode().soup()?"일반 지형에서 Soup PvP를 시작합니다.":"새 맵을 만들고 광물 시간을 시작합니다.", "",
                            "접속자: " + (enough ? "<white>" : "<red>") + online + "명 <dark_gray>(최소 " + settings().minPlayers() + "명)")
                    .build(), click -> {
                playClick();
                game.start(viewer);
                refreshSoon();
            });
        } else {
            disabled(10, "게임 시작", loading ? "맵을 준비하는 중입니다." : "이미 게임이 진행 중입니다.");
        }

        // 일시정지 / 재개
        if (state.isRunning()) {
            if (game.isPaused()) {
                set(12, ItemBuilder.of(Material.LIME_DYE).name("<green><bold>재개").lore("멈춘 타이머와 자기장을 다시 움직입니다.").build(),
                        click -> {
                            playClick();
                            game.resume(viewer);
                            refreshSoon();
                        });
            } else {
                set(12, ItemBuilder.of(Material.YELLOW_DYE).name("<yellow><bold>일시정지").lore("타이머와 자기장을 멈추고 PvP를 차단합니다.").build(),
                        click -> {
                            playClick();
                            game.pause(viewer);
                            refreshSoon();
                        });
            }
        } else {
            disabled(12, "일시정지", "광물 시간이나 킬타임에만 쓸 수 있습니다.");
        }

        // 다음 단계로
        String next = switch (state) {
            case PREP -> "광물 시간 → 킬타임";
            case KILL -> game.round().mode().survival() ? null : game.round().mode().soup() ? "최다 킬 집계 후 종료" : "킬타임 → 종료(무승부)";
            case END -> "종료 연출 → 로비";
            case LOBBY -> null;
        };
        if (next != null && !loading) {
            set(14, ItemBuilder.of(Material.ORANGE_CONCRETE).name("<gold><bold>다음 단계로").lore(next).build(), click -> {
                playClick();
                game.skip(viewer);
                refreshSoon();
            });
        } else {
            disabled(14, "다음 단계로", state == GameState.KILL ? "최후 생존전은 건너뛸 수 없습니다." : "진행 중인 게임이 없습니다.");
        }

        // 강제 종료
        if (state != GameState.LOBBY || loading) {
            set(16, ItemBuilder.of(Material.RED_CONCRETE).name("<red><bold>강제 종료")
                    .lore("승패 없이 모두 로비로 돌려보내고", "게임 월드를 삭제합니다.").build(), click -> {
                playClick();
                menus.open(new ConfirmMenu(menus, viewer, "정말 게임을 강제 종료할까요?",
                        () -> game.forceStop(viewer), () -> new ControlMenu(menus, viewer)));
            });
        } else {
            disabled(16, "강제 종료", "진행 중인 게임이 없습니다.");
        }

        if (state == GameState.KILL && game.round().mode().killRace()) {
            var phase = game.phase();
            numberButton(22, Material.CLOCK, "현재 경기 남은 시간", java.util.List.of("즉시 적용 · 0초는 무제한"),
                    kr.fhmc.battleroyale.gui.NumberSpec.seconds(0,86400,60,300),phase::remaining,v->{
                        if (game.phase()==phase && kr.fhmc.battleroyale.util.Permissions.canControl(viewer)) phase.setRemaining((int)v);
                    },null,false);
        }
        backButton(18, () -> new MainMenu(menus, viewer));
    }

    private void disabled(int slot, String name, String reason) {
        set(slot, ItemBuilder.of(Material.GRAY_DYE).name("<dark_gray>" + name).lore("<dark_gray>" + reason).build(),
                click -> playError());
    }
}
