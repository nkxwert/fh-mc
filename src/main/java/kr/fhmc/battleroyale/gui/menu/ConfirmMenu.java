package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/** 위험한 작업 전에 한 번 더 묻는 확인 창 */
public final class ConfirmMenu extends Menu {

    private final String question;
    private final Runnable onConfirm;
    private final Supplier<Menu> back;

    public ConfirmMenu(MenuManager menus, Player viewer, String question, Runnable onConfirm, Supplier<Menu> back) {
        super(menus, viewer);
        this.question = question;
        this.onConfirm = onConfirm;
        this.back = back;
    }

    @Override
    protected String title() {
        return "<dark_gray>확인";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        set(4, ItemBuilder.of(Material.PAPER).name("<yellow>" + question).build());
        set(11, ItemBuilder.of(Material.LIME_CONCRETE).name("<green><bold>확인").build(), click -> {
            onConfirm.run();
            menus.open(back.get());
        });
        set(15, ItemBuilder.of(Material.RED_CONCRETE).name("<red><bold>취소").build(), click -> {
            playClick();
            menus.open(back.get());
        });
    }
}
