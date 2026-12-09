package kr.fhmc.battleroyale.gui.menu;

import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/** 플레이어 머리 아이콘 */
final class PlayerHeads {

    private PlayerHeads() {
    }

    static ItemStack of(OfflinePlayer player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
        return head;
    }
}
