package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.SupplySettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 보급 상자 내용물 편집: 위 3줄(27칸)이 후보 아이템, 상자마다 그중 몇 개를 무작위로 넣습니다. 닫으면 저장. */
public final class SupplyLootEditor extends Menu {

    static final NumberSpec PICKS = NumberSpec.integer(1, SupplySettings.POOL_SIZE, 1, 5);
    private boolean saved;
    private final boolean soup;

    public SupplyLootEditor(MenuManager menus, Player viewer) {
        super(menus, viewer);
        soup = settings().mode().soup();
    }

    @Override
    protected String title() {
        return "<dark_gray>" + (soup ? "Soup PvP" : "배틀로얄") + " · 보급 상자 내용물";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    public boolean isEditableSlot(int slot) {
        return slot >= 0 && slot < SupplySettings.POOL_SIZE;
    }

    @Override
    public boolean hasEditableSlots() {
        return true;
    }

    @Override
    protected void onFirstOpen(Inventory inventory) {
        List<ItemStack> pool = settings().supply(soup).pool();
        for (int i = 0; i < pool.size() && i < SupplySettings.POOL_SIZE; i++) {
            inventory.setItem(i, pool.get(i));
        }
    }

    @Override
    protected void draw() {
        SupplySettings supply = settings().supply(soup);
        numberButton(31, Material.CHEST, "상자당 아이템 수", List.of("후보 중 무작위로 고를 개수(중복 없음)"),
                PICKS, supply::picks, v -> supply.setPicks((int) v), v -> (int) v + "개");
        set(29, ItemBuilder.of(Material.BOOK).name("<gold>사용법")
                .lore("위 3줄에 후보 아이템을 넣으세요.", "보급 상자마다 그중 일부를 무작위로 넣습니다.", "",
                        "창을 닫으면 자동으로 저장됩니다.").build());
        set(33, ItemBuilder.of(Material.LAVA_BUCKET).name("<red>모두 비우기").build(), click -> {
            for (int i = 0; i < SupplySettings.POOL_SIZE; i++) {
                getInventory().setItem(i, null);
            }
            playClick();
        });
        set(35, ItemBuilder.of(Material.LIME_CONCRETE).name("<green>저장하고 돌아가기").build(), click -> {
            playClick();
            menus.open(new InterventionMenu(menus, viewer));
        });
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (isTopSlot(event) && !isEditableSlot(event.getRawSlot())) {
            event.setCancelled(true);
            super.handleClick(event);
        }
    }

    @Override
    public void onClose() {
        if (saved) {
            return;
        }
        saved = true;
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < SupplySettings.POOL_SIZE; i++) {
            ItemStack item = getInventory().getItem(i);
            if (item != null && !item.isEmpty()) {
                items.add(item.clone());
            }
        }
        settings().supply(soup).setPool(items);
        menus.unlockKitEditor(viewer);
        Messages.send(viewer, "<green>보급 상자 후보를 저장했습니다. <gray>(<count>개)", ph("count", items.size()));
    }
}
