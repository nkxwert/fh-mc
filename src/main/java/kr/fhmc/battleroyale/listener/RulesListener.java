package kr.fhmc.battleroyale.listener;

import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;

import java.util.concurrent.ThreadLocalRandom;

/** 수치 규칙: 화로 속도(화로·용광로·훈연기 제련 시간 배율), 광물 드롭 배율 */
public final class RulesListener implements Listener {

    private final GameManager game;

    public RulesListener(GameManager game) {
        this.game = game;
    }

    /** 광석 하나에서 나오는 개수에 배율을 곱합니다(자동 제련·광물 2배 규칙보다 먼저). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOreDrop(BlockDropItemEvent event) {
        if (!game.worlds().isGameWorld(event.getBlock().getWorld())) return;
        var round = game.round();
        if (round == null || round.oreDropMultiplier() <= 1.0) {
            return;
        }
        Material type = event.getBlockState().getType();
        if (!type.name().endsWith("_ORE") && type != Material.ANCIENT_DEBRIS) {
            return;
        }
        double mult = round.oreDropMultiplier();
        for (Item item : event.getItems()) {
            ItemStack stack = item.getItemStack();
            double exact = stack.getAmount() * mult;
            int total = (int) exact + (ThreadLocalRandom.current().nextDouble() < exact - (int) exact ? 1 : 0);
            int max = stack.getMaxStackSize();
            stack.setAmount(Math.min(max, total));
            item.setItemStack(stack);
            // 한 묶음을 넘는 만큼은 따로 떨어뜨립니다.
            for (int left = total - max; left > 0; left -= max) {
                ItemStack extra = stack.clone();
                extra.setAmount(Math.min(max, left));
                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation().add(0.5, 0.5, 0.5), extra);
            }
        }
    }

    @EventHandler
    public void onSmelt(FurnaceStartSmeltEvent event) {
        if (!game.worlds().isGameWorld(event.getBlock().getWorld())) {
            return;
        }
        var round = game.round();
        if (round == null) {
            return;
        }
        double speed = round.furnaceSpeed();
        if (speed != 1.0) {
            event.setTotalCookTime(Math.max(1, (int) Math.round(event.getTotalCookTime() / speed)));
        }
    }
}
