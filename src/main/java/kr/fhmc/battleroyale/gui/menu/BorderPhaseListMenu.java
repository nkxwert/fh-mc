package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 자기장 단계 목록: 단계 추가, 단계 선택 후 편집 */
public final class BorderPhaseListMenu extends Menu {

    /** 단계를 보여줄 칸(최대 21단계) */
    static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    public BorderPhaseListMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>자기장 단계";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        List<BorderPhase> phases = s.borderPhases();
        List<String> info = new ArrayList<>(ProgressMenu.summary(s));
        info.add("");
        info.add("<dark_gray>각 단계: 대기 → 축소 순서로 진행됩니다.");
        set(4, ItemBuilder.of(Material.BEACON).name("<gold>자기장 단계").lore(info).build());

        double from = s.borderStartSize();
        for (int i = 0; i < phases.size() && i < SLOTS.length; i++) {
            BorderPhase phase = phases.get(i);
            int index = i;
            set(SLOTS[i], ItemBuilder.of(Material.PRISMARINE_SHARD).amount(i + 1)
                    .name("<gold>" + (i + 1) + "단계")
                    .lore(describe(from, phase))
                    .lore("", "<white>클릭</white>: 편집").build(), click -> {
                playClick();
                menus.open(new BorderPhaseEditMenu(menus, viewer, index));
            });
            from = phase.targetSize();
        }

        if (phases.size() < SLOTS.length) {
            double last = phases.isEmpty() ? s.borderStartSize() : phases.getLast().targetSize();
            set(49, ItemBuilder.of(Material.LIME_DYE).name("<green>단계 추가")
                    .lore("대기 1분, 현재 마지막 크기의 절반까지 2분 동안", "줄어드는 단계를 맨 뒤에 추가합니다.").build(), click -> {
                List<BorderPhase> list = new ArrayList<>(settings().borderPhases());
                double base = list.isEmpty() ? settings().borderStartSize() : list.getLast().targetSize();
                list.add(new BorderPhase(60, Math.max(1, Math.round(base / 2)), 120));
                settings().setBorderPhases(list);
                playClick();
            });
        } else {
            set(49, ItemBuilder.of(Material.GRAY_DYE).name("<dark_gray>단계 추가").lore("<dark_gray>최대 " + SLOTS.length + "단계까지 만들 수 있습니다.").build(),
                    click -> playError());
        }
        if (!phases.isEmpty()) {
            set(53, ItemBuilder.of(Material.TNT).name("<red>모든 단계 삭제").lore("자기장이 줄어들지 않게 됩니다.").build(), click ->
                    menus.open(new ConfirmMenu(menus, viewer, "자기장 단계를 모두 삭제할까요?", () -> {
                        settings().setBorderPhases(List.of());
                        Messages.send(viewer, "<yellow>자기장 단계를 모두 삭제했습니다.");
                    }, () -> new BorderPhaseListMenu(menus, viewer))));
        }
        backButton(45, () -> new ProgressMenu(menus, viewer));
    }

    /** 단계 설명(속도와 경고 포함) */
    static List<String> describe(double from, BorderPhase phase) {
        List<String> lore = new ArrayList<>();
        lore.add("대기: <white>" + TimeFormat.korean(phase.waitSeconds()));
        lore.add("크기: <white>" + (int) from + " → " + (int) phase.targetSize());
        lore.add("축소 시간: <white>" + (phase.shrinkSeconds() == 0 ? "즉시" : TimeFormat.korean(phase.shrinkSeconds())));
        if (phase.targetSize() < from && phase.shrinkSeconds() > 0) {
            lore.add("속도: <white>초당 " + String.format("%.2f", speed(from, phase)) + "블록 <dark_gray>(한 변 길이 기준)");
        }
        if (phase.targetSize() > from) {
            lore.add("<red>⚠ 목표 크기가 이전보다 커서 자기장이 넓어집니다.");
        }
        return lore;
    }

    /** 한 변 길이가 1초에 줄어드는 양 */
    static double speed(double from, BorderPhase phase) {
        return phase.shrinkSeconds() <= 0 ? 0 : (from - phase.targetSize()) / phase.shrinkSeconds();
    }
}
