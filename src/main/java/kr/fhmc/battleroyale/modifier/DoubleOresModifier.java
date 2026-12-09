package kr.fhmc.battleroyale.modifier;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 광물 2배: 광석을 캐면 드롭이 두 배가 됩니다. (맵 설정의 광물 배율과 별개로 함께 적용됩니다) */
public final class DoubleOresModifier extends Modifier {

    @Override
    public String id() {
        return "double_ores";
    }

    @Override
    public String displayName() {
        return "광물 2배";
    }

    @Override
    public Material icon() {
        return Material.DIAMOND;
    }

    @Override
    public List<String> description() {
        return List.of("광석을 캐면 나오는 아이템이 두 배가 됩니다.", "<dark_gray>맵 설정의 광물 배율(매장량)과는 별개입니다.");
    }

    static boolean isOre(Material material) {
        return material.name().endsWith("_ORE") || material == Material.ANCIENT_DEBRIS;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!isGameWorld(event.getBlock().getWorld()) || !isOre(event.getBlockState().getType())) {
            return;
        }
        for (Item item : event.getItems()) {
            ItemStack stack = item.getItemStack();
            stack.setAmount(Math.min(stack.getMaxStackSize(), stack.getAmount() * 2));
            item.setItemStack(stack);
        }
    }
}
