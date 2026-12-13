package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** 자기장 단계 하나 편집: 대기 시간, 목표 크기, 축소 시간(또는 속도), 삭제 */
public final class BorderPhaseEditMenu extends Menu {

    static final NumberSpec WAIT = NumberSpec.seconds(0, 86400, 10, 60);
    static final NumberSpec TARGET = NumberSpec.integer(1, 60000, 10, 100);
    static final NumberSpec SHRINK = NumberSpec.seconds(0, 86400, 10, 60);
    static final NumberSpec SPEED = NumberSpec.decimal(0.1, 100, 0.5, 5, 2);

    private final int index;

    public BorderPhaseEditMenu(MenuManager menus, Player viewer, int index) {
        super(menus, viewer);
        this.index = index;
    }

    @Override
    protected String title() {
        return "<dark_gray>자기장 " + (index + 1) + "단계";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        List<BorderPhase> phases = s.borderPhases();
        backButton(18, () -> new BorderPhaseListMenu(menus, viewer));
        if (index >= phases.size()) {
            set(13, ItemBuilder.of(Material.BARRIER).name("<red>삭제된 단계입니다").build());
            return;
        }
        BorderPhase phase = phases.get(index);
        double from = index == 0 ? s.borderStartSize() : phases.get(index - 1).targetSize();

        set(4, ItemBuilder.of(Material.PRISMARINE_SHARD).name("<gold>" + (index + 1) + "단계")
                .lore(BorderPhaseListMenu.describe(from, phase)).build());

        numberButton(10, Material.CLOCK, "대기 시간", List.of("이전 단계가 끝난 뒤 축소를 시작하기까지"),
                WAIT, phase::waitSeconds, v -> update(p -> new BorderPhase((int) v, p.targetSize(), p.shrinkSeconds())), null);
        numberButton(12, Material.BEACON, "목표 크기", List.of("이 단계가 끝났을 때 자기장 한 변의 길이", "<dark_gray>이전 크기: " + (int) from),
                TARGET, phase::targetSize, v -> update(p -> new BorderPhase(p.waitSeconds(), v, p.shrinkSeconds())), null);
        numberButton(14, Material.SAND, "축소 시간", List.of("목표 크기까지 줄어드는 데 걸리는 시간", "0이면 즉시 줄어듭니다."),
                SHRINK, phase::shrinkSeconds, v -> update(p -> new BorderPhase(p.waitSeconds(), p.targetSize(), (int) v)),
                v -> v == 0 ? "즉시" : SHRINK.format(v));

        double distance = from - phase.targetSize();
        if (distance > 0 && phase.shrinkSeconds() > 0) {
            numberButton(16, Material.SUGAR, "축소 속도", List.of("한 변 길이가 1초에 줄어드는 블록 수", "바꾸면 축소 시간이 자동으로 계산됩니다."),
                    SPEED, () -> BorderPhaseListMenu.speed(from, phase),
                    v -> update(p -> new BorderPhase(p.waitSeconds(), p.targetSize(), (int) Math.max(1, Math.round(distance / v)))),
                    v -> "초당 " + SPEED.format(v) + "블록");
        } else {
            set(16, ItemBuilder.of(Material.GRAY_DYE).name("<dark_gray>축소 속도")
                    .lore("<dark_gray>목표 크기가 이전보다 작고 축소 시간이 있어야", "<dark_gray>속도를 계산할 수 있습니다.").build(), click -> playError());
        }

        set(26, ItemBuilder.of(Material.TNT).name("<red>이 단계 삭제").build(), click -> {
            List<BorderPhase> list = new ArrayList<>(settings().borderPhases());
            if (index < list.size()) {
                list.remove(index);
                settings().setBorderPhases(list);
            }
            playClick();
            menus.open(new BorderPhaseListMenu(menus, viewer));
        });
    }

    private void update(UnaryOperator<BorderPhase> change) {
        List<BorderPhase> list = new ArrayList<>(settings().borderPhases());
        if (index < list.size()) {
            list.set(index, change.apply(list.get(index)));
            settings().setBorderPhases(list);
        }
    }
}
