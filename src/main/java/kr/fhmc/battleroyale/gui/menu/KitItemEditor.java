package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 지급품 아이템 편집 창. 칸 배치가 플레이어 인벤토리와 같습니다.
 * <pre>
 *  0~26 : 인벤토리 윗부분(9~35번 칸)
 * 27~35 : 핫바(0~8번 칸)
 * 36~40 : 투구, 상의, 바지, 신발, 왼손
 * </pre>
 * 창을 닫으면 넣은 그대로 저장됩니다.
 */
public final class KitItemEditor extends Menu {

    /** 편집기 칸 → 플레이어 인벤토리 칸 */
    private static final int[] TO_PLAYER_SLOT = new int[41];

    static {
        for (int i = 0; i < 27; i++) {
            TO_PLAYER_SLOT[i] = i + 9;
        }
        for (int i = 0; i < 9; i++) {
            TO_PLAYER_SLOT[27 + i] = i;
        }
        TO_PLAYER_SLOT[36] = 39; // 투구
        TO_PLAYER_SLOT[37] = 38; // 상의
        TO_PLAYER_SLOT[38] = 37; // 바지
        TO_PLAYER_SLOT[39] = 36; // 신발
        TO_PLAYER_SLOT[40] = 40; // 왼손
    }

    private boolean saved;

    private final boolean soup;

    public KitItemEditor(MenuManager menus, Player viewer, boolean soup) {
        super(menus, viewer);
        this.soup = soup;
    }

    @Override
    protected String title() {
        return "<dark_gray>" + (soup ? "Soup PvP · " : "배틀로얄 · ") + "지급품 아이템 (닫으면 저장)";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    public boolean isEditableSlot(int slot) {
        return slot >= 0 && slot <= 40;
    }

    @Override
    public boolean hasEditableSlots() {
        return true;
    }

    @Override
    protected void onFirstOpen(Inventory inventory) {
        Map<Integer, ItemStack> items = settings().kit(soup).items();
        for (int i = 0; i <= 40; i++) {
            inventory.setItem(i, items.get(TO_PLAYER_SLOT[i]));
        }
    }

    @Override
    protected void draw() {
        String[] labels = {"투구", "상의", "바지", "신발", "왼손"};
        Material[] icons = {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_LEGGINGS,
                Material.LEATHER_BOOTS, Material.SHIELD};
        for (int i = 0; i < labels.length; i++) {
            set(45 + i, ItemBuilder.of(icons[i]).name("<gray>↑ " + labels[i] + " 칸").build());
        }
        set(51, ItemBuilder.of(Material.BOOK).name("<gold>사용법")
                .lore("위 4줄은 플레이어 인벤토리와 같은 배치입니다.",
                        "  1~3줄: 인벤토리, 4줄: 핫바",
                        "5줄 왼쪽 5칸: 투구 · 상의 · 바지 · 신발 · 왼손",
                        "",
                        "창을 닫으면 자동으로 저장됩니다.").build());
        set(52, ItemBuilder.of(Material.LAVA_BUCKET).name("<red>모두 비우기").build(), click -> {
            for (int i = 0; i <= 40; i++) {
                getInventory().setItem(i, null);
            }
            playClick();
        });
        set(53, ItemBuilder.of(Material.LIME_CONCRETE).name("<green>저장하고 돌아가기").build(), click -> {
            playClick();
            menus.open(new KitMenu(menus, viewer, soup));
        });
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        // 위쪽 창의 버튼 칸만 막고, 편집 칸과 플레이어 인벤토리는 자유롭게 쓸 수 있습니다.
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
        Map<Integer, ItemStack> items = new HashMap<>();
        for (int i = 0; i <= 40; i++) {
            ItemStack item = getInventory().getItem(i);
            if (item != null && !item.isEmpty()) {
                items.put(TO_PLAYER_SLOT[i], item.clone());
            }
        }
        settings().kit(soup).setItems(items);
        menus.unlockKitEditor(viewer);
        Messages.send(viewer, "<green>지급품 아이템을 저장했습니다. <gray>(<count>칸)", ph("count", items.size()));
    }
}
