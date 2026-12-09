package kr.fhmc.battleroyale.util;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** 플러그인 전용 아이템 생성과 판별 */
public final class Items {

    private static NamespacedKey adminKey;

    private Items() {
    }

    public static void init(Plugin plugin) {
        adminKey = new NamespacedKey(plugin, "admin_item");
    }

    /** 관리자 GUI를 여는 네더의 별 */
    public static ItemStack adminStar() {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        item.editMeta(meta -> {
            meta.displayName(Messages.mm("<!italic><gradient:#ffaa00:#ff5555><bold>배틀로얄 관리</bold></gradient> <gray>(우클릭)"));
            meta.lore(List.of(
                    Messages.mm("<!italic><gray>우클릭하면 관리자 메뉴를 엽니다."),
                    Messages.mm("<!italic><dark_gray>관리자 전용 아이템")));
            meta.getPersistentDataContainer().set(adminKey, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    public static boolean isAdminStar(ItemStack item) {
        if (item == null || item.getType() != Material.NETHER_STAR || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(adminKey, PersistentDataType.BYTE);
    }
}
