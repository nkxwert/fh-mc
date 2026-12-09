package kr.fhmc.battleroyale.world;

import org.bukkit.World;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 바닐라 지형을 그대로 생성하고, 마지막에 우리 블록 채우기 단계(광물 배율)만 덧붙이는 생성기.
 */
public final class GameChunkGenerator extends ChunkGenerator {

    private final List<BlockPopulator> populators;

    public GameChunkGenerator(List<BlockPopulator> populators) {
        this.populators = List.copyOf(populators);
    }

    @Override
    public boolean shouldGenerateNoise() {
        return true;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return true;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return true;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return true;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return true;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return true;
    }

    @Override
    public @NotNull List<BlockPopulator> getDefaultPopulators(@NotNull World world) {
        return populators;
    }
}
