package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.KitSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 5. 지급품 편집: 아이템, 레벨, 포션 효과 */
public final class KitMenu extends Menu {

    static final NumberSpec LEVEL = NumberSpec.integer(0, 10000, 1, 10);

    public KitMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>지급품 편집";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        KitSettings kit = settings().kit();
        set(4, ItemBuilder.of(Material.CHEST).name("<gold>기본 지급품")
                .lore("광물 시간이 시작될 때 모든 참가자에게 지급됩니다.", "",
                        "아이템: <white>" + kit.items().size() + "칸",
                        "레벨: <white>" + kit.level(),
                        "포션 효과: <white>" + kit.effects().size() + "개").build());

        set(11, ItemBuilder.of(Material.CHEST).name("<gold>아이템 편집")
                .lore("상자 창에 아이템을 넣으면 그대로 저장됩니다.", "인첸트·이름·내구도도 보존됩니다.", "",
                        "<white>클릭</white>: 편집 창 열기").build(), click -> {
            if (!menus.lockKitEditor(viewer)) {
                playError();
                Messages.send(viewer, "<red><name>님이 지급품을 편집하고 있습니다.", ph("name", menus.kitEditorName()));
                return;
            }
            playClick();
            menus.open(new KitItemEditor(menus, viewer));
        });
        numberButton(13, Material.EXPERIENCE_BOTTLE, "레벨", List.of("지급할 경험치 레벨(인첸트용)"),
                LEVEL, kit::level, v -> kit.setLevel((int) v), v -> (int) v + "레벨");
        set(15, ItemBuilder.of(Material.POTION).name("<gold>포션 효과")
                .lore("현재 <white>" + kit.effects().size() + "개", "", "<white>클릭</white>: 효과 편집").build(), click -> {
            playClick();
            menus.open(new KitEffectMenu(menus, viewer));
        });
        backButton(18, () -> new MainMenu(menus, viewer));
    }
}
