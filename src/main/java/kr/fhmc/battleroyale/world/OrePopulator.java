package kr.fhmc.battleroyale.world;

import org.bukkit.Material;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 광물 배율을 적용하는 블록 채우기 단계.
 * - 배율 > 1: 바닐라 광물 주변의 돌을 같은 광물로 바꿔 광맥을 키웁니다.
 * - 배율 < 1: 바닐라 광물 일부를 돌로 되돌립니다.
 * 바닐라 생성이 끝난 청크마다 한 번씩 호출됩니다.
 */
public final class OrePopulator extends BlockPopulator {

    /** 광물 → (일반 돌 버전, 심층암 버전) */
    private static final Map<Material, Material[]> VARIANTS = new EnumMap<>(Material.class);
    /** 광물로 바꿀 수 있는 돌 */
    private static final Set<Material> STONES = EnumSet.of(Material.STONE, Material.GRANITE, Material.DIORITE,
            Material.ANDESITE, Material.TUFF);
    private static final Set<Material> DEEPSLATES = EnumSet.of(Material.DEEPSLATE);

    static {
        pair(Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE);
        pair(Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE);
        pair(Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE);
        pair(Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE);
        pair(Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE);
        pair(Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE);
        pair(Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE);
        pair(Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE);
    }

    private static void pair(Material stone, Material deepslate) {
        Material[] both = {stone, deepslate};
        VARIANTS.put(stone, both);
        VARIANTS.put(deepslate, both);
    }

    private final double multiplier;

    public OrePopulator(double multiplier) {
        this.multiplier = multiplier;
    }

    @Override
    public void populate(@NotNull WorldInfo info, @NotNull Random random, int chunkX, int chunkZ,
                         @NotNull LimitedRegion region) {
        if (multiplier == 1.0) {
            return;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;

        // 1) 먼저 광물 위치를 모읍니다(바꾸는 도중 새로 만든 광물을 다시 세지 않도록).
        List<int[]> ores = new ArrayList<>();
        for (int x = baseX; x < baseX + 16; x++) {
            for (int z = baseZ; z < baseZ + 16; z++) {
                for (int y = info.getMinHeight(); y < info.getMaxHeight(); y++) {
                    if (VARIANTS.containsKey(region.getType(x, y, z))) {
                        ores.add(new int[]{x, y, z});
                    }
                }
            }
        }

        // 2) 배율에 따라 늘리거나 줄입니다.
        if (multiplier < 1.0) {
            double removeChance = 1.0 - multiplier;
            for (int[] p : ores) {
                if (random.nextDouble() < removeChance) {
                    Material ore = region.getType(p[0], p[1], p[2]);
                    boolean deep = VARIANTS.get(ore)[1] == ore;
                    region.setType(p[0], p[1], p[2], deep ? Material.DEEPSLATE : Material.STONE);
                }
            }
            return;
        }

        double extra = multiplier - 1.0;
        for (int[] p : ores) {
            Material[] variants = VARIANTS.get(region.getType(p[0], p[1], p[2]));
            int copies = (int) extra + (random.nextDouble() < extra - (int) extra ? 1 : 0);
            for (int i = 0; i < copies; i++) {
                // 주변 칸(최대 2칸 거리) 중 무작위 하나를 시도합니다.
                int x = p[0] + random.nextInt(5) - 2;
                int y = p[1] + random.nextInt(5) - 2;
                int z = p[2] + random.nextInt(5) - 2;
                if (y < info.getMinHeight() || y >= info.getMaxHeight() || !region.isInRegion(x, y, z)) {
                    continue;
                }
                Material host = region.getType(x, y, z);
                if (STONES.contains(host)) {
                    region.setType(x, y, z, variants[0]);
                } else if (DEEPSLATES.contains(host)) {
                    region.setType(x, y, z, variants[1]);
                }
            }
        }
    }
}
