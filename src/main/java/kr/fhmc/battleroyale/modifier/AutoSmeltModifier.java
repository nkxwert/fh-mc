package kr.fhmc.battleroyale.modifier;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/** 자동 제련: 광물을 캐면 주괴로 바로 나옵니다. */
public final class AutoSmeltModifier extends Modifier {

    private static final Map<Material, Material> SMELT = Map.ofEntries(
            Map.entry(Material.RAW_IRON, Material.IRON_INGOT),
            Map.entry(Material.RAW_GOLD, Material.GOLD_INGOT),
            Map.entry(Material.RAW_COPPER, Material.COPPER_INGOT),
            Map.entry(Material.IRON_ORE, Material.IRON_INGOT),
            Map.entry(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT),
            Map.entry(Material.GOLD_ORE, Material.GOLD_INGOT),
            Map.entry(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT),
            Map.entry(Material.COPPER_ORE, Material.COPPER_INGOT),
            Map.entry(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT),
            Map.entry(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP));

    @Override
    public String id() {
        return "auto_smelt";
    }

    @Override
    public String displayName() {
        return "자동 제련";
    }

    @Override
    public Material icon() {
        return Material.FURNACE;
    }

    @Override
    public List<String> description() {
        return List.of("철·금·구리를 캐면 주괴로 바로 나옵니다.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!isGameWorld(event.getBlock().getWorld())) {
            return;
        }
        smelt(event);
    }

    public static void smelt(BlockDropItemEvent event) {
        for (Item item : event.getItems()) {
            ItemStack stack = item.getItemStack();
            Material result = SMELT.get(stack.getType());
            if (result != null) {
                item.setItemStack(stack.withType(result));
            }
        }
    }
}
