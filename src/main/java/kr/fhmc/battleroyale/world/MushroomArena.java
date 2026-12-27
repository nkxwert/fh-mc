package kr.fhmc.battleroyale.world;

import org.bukkit.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.Random;
import static org.bukkit.Material.*;

/** 좌표만으로 청크를 생성한다. 다른 청크나 서버 상태에 접근하지 않는다. */
public final class MushroomArena extends ChunkGenerator {
    public static final int FLOOR = 64;

    @Override public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, .5, FLOOR + 1, .5);
    }

    @Override public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        data.setRegion(0, FLOOR - 2, 0, 16, FLOOR - 1, 16, BEDROCK);
        data.setRegion(0, FLOOR - 1, 0, 16, FLOOR, 16, STONE);
        for (int i=0; i<16; i++) for (int j=0; j<16; j++) {
            int x = Math.abs(cx * 16 + i), z = Math.abs(cz * 16 + j);
            int a = Math.max(x,z), b = Math.min(x,z);
            data.setBlock(i, FLOOR, j, paving(a,b));
            if (a > 48) continue;
            if (a == 48) {
                data.setRegion(i, FLOOR+1, j, i+1, FLOOR+6, j+1, b%8==0 ? DEEPSLATE_BRICKS : CYAN_STAINED_GLASS);
                data.setBlock(i,FLOOR+6,j,b%8==0 ? SEA_LANTERN : WAXED_OXIDIZED_COPPER);
                continue;
            }
            int inner = square(a-13) + square(b-13);
            int outer = square(a-34) + square(b-16);
            int d = Math.min(inner,outer);
            if (d <= 25) {
                if (d <= 2) data.setRegion(i,FLOOR+1,j,i+1,FLOOR+6,j+1,BONE_BLOCK);
                data.setBlock(i,FLOOR+6,j,d<=9 ? SEA_LANTERN : RED_CONCRETE);
                for (int h=7; h<=9; h++) {
                    if (d <= square(11-h)) data.setBlock(i,FLOOR+h,j,
                            (a+2*b+h)%5==0 ? WHITE_CONCRETE : RED_CONCRETE);
                }
            } else if ((a==24 && b>=4 && b<=8) || (a==8 && b>=2 && b<=4)) {
                data.setBlock(i,FLOOR+1,j,DEEPSLATE_BRICKS);
                data.setBlock(i,FLOOR+2,j,b%4==0 ? SEA_LANTERN : MOSSY_STONE_BRICKS);
            }
        }
    }

    private static int square(int v) { return v*v; }
    private static Material paving(int a, int b) {
        if (a>=46) return DEEPSLATE_BRICKS;
        int r = square(a)+square(b);
        if (r<=2 || (a%8==0 && b%8==0)) return SEA_LANTERN;
        if (r>=25 && r<36 || r>=900 && r<961) return WAXED_OXIDIZED_COPPER;
        if (b<=1 || a-b<=1) return SPRUCE_PLANKS;
        return r<100 ? POLISHED_ANDESITE : SMOOTH_STONE;
    }
}
