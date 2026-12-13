package kr.fhmc.battleroyale.world;

import org.bukkit.Material;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OrePopulatorTest {

    private static final int MIN_Y = 0, MAX_Y = 64;

    /** 청크 (0,0) 주변 ±16칸이 모두 돌인 지역에 광물을 흩어 놓고 배율을 적용한 뒤 광물 수를 셉니다. */
    private static int oresAfter(double multiplier) {
        Map<Long, Material> blocks = new HashMap<>();
        Random layout = new Random(1);
        int original = 0;
        for (int i = 0; i < 40; i++) {
            int x = layout.nextInt(16), y = 5 + layout.nextInt(50), z = layout.nextInt(16);
            if (blocks.put(key(x, y, z), Material.IRON_ORE) == null) {
                original++;
            }
        }
        LimitedRegion region = (LimitedRegion) Proxy.newProxyInstance(LimitedRegion.class.getClassLoader(),
                new Class<?>[]{LimitedRegion.class}, (proxy, m, a) -> switch (m.getName()) {
                    case "getType" -> blocks.getOrDefault(key((int) a[0], (int) a[1], (int) a[2]), Material.STONE);
                    case "setType" -> blocks.put(key((int) a[0], (int) a[1], (int) a[2]), (Material) a[3]);
                    case "getHighestBlockYAt" -> MAX_Y - 1;
                    case "isInRegion" -> a.length == 3 && (int) a[0] >= -16 && (int) a[0] < 32 && (int) a[2] >= -16 && (int) a[2] < 32;
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        WorldInfo info = (WorldInfo) Proxy.newProxyInstance(WorldInfo.class.getClassLoader(),
                new Class<?>[]{WorldInfo.class}, (proxy, m, a) -> switch (m.getName()) {
                    case "getMinHeight" -> MIN_Y;
                    case "getMaxHeight" -> MAX_Y;
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        new OrePopulator(multiplier).populate(info, new Random(2), 0, 0, region);
        int count = (int) blocks.values().stream().filter(t -> t == Material.IRON_ORE).count();
        return count * 1000 / original; // 원래 대비 배율 ×1000
    }

    private static long key(int x, int y, int z) {
        return ((long) x & 0xFFFF) << 32 | ((long) y & 0xFFFF) << 16 | ((long) z & 0xFFFF);
    }

    @Test
    void 높은_배율도_광물_수가_배율만큼_늘어남() {
        int ratio = oresAfter(10.0);
        assertTrue(ratio >= 9500 && ratio <= 10500, "×10 → " + ratio / 1000.0);
        int ratio3 = oresAfter(3.0);
        assertTrue(ratio3 >= 2700 && ratio3 <= 3300, "×3 → " + ratio3 / 1000.0);
    }
}
