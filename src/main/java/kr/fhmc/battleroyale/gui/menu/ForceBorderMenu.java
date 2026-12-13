package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

/** 자기장 강제 축소: 목표 크기와 걸리는 시간을 정하고 실행 */
public final class ForceBorderMenu extends Menu {

    static final NumberSpec TARGET = NumberSpec.integer(1, 60000, 10, 100);
    static final NumberSpec SECONDS = NumberSpec.seconds(0, 86400, 5, 30);

    private double target = -1;
    private double seconds = 30;

    public ForceBorderMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>자기장 강제 축소";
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
        World world = game().worlds().current();
        double current = world == null ? 0 : world.getWorldBorder().getSize();
        if (target < 0) {
            target = Math.max(TARGET.min(), Math.round(current / 2 / 10) * 10.0);
        }
        set(4, ItemBuilder.of(Material.BEACON).name("<gold>현재 자기장")
                .lore(world == null ? "<gray>게임 중이 아닙니다." : "크기: <white>" + (int) current + "블록").build());
        numberButton(11, Material.COMPASS, "목표 크기", List.of("이 크기(한 변 길이)까지 줄입니다."),
                TARGET, () -> target, v -> { target = v; refreshSoon(); }, v -> (int) v + "블록");
        numberButton(13, Material.CLOCK, "걸리는 시간", List.of("0이면 즉시 줄어듭니다."),
                SECONDS, () -> seconds, v -> { seconds = v; refreshSoon(); },
                v -> v <= 0 ? "즉시" : TimeFormat.korean((int) v));
        set(15, ItemBuilder.of(Material.TNT).name("<red><bold>실행")
                .lore("<white>" + (int) target + "</white>블록까지 " + (seconds <= 0 ? "즉시" : TimeFormat.korean((int) seconds) + " 동안"),
                        "", "<gray>이후 예정된 단계는 현재 크기보다 큰 경우 건너뜁니다.").build(), click -> {
            if (game().forceShrink(viewer, target, (int) seconds)) {
                playClick();
                menus.open(new InterventionMenu(menus, viewer));
            } else {
                playError();
            }
        });
        backButton(18, () -> new InterventionMenu(menus, viewer));
    }
}
