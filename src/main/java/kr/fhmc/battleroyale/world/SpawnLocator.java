package kr.fhmc.battleroyale.world;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * 게임 월드에서 안전한 스폰 지점을 비동기로 찾습니다.
 * - 물/용암 등 위험한 바닥은 피합니다.
 * - 참가자끼리 최소 거리를 지킵니다. 자리가 부족하면 최소 거리를 20%씩 줄입니다.
 * 청크는 비동기로 불러오므로 서버가 멈추지 않습니다.
 */
public final class SpawnLocator {

    private static final Set<Material> UNSAFE_GROUND = EnumSet.of(
            Material.WATER, Material.LAVA, Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.FIRE,
            Material.SOUL_FIRE, Material.POINTED_DRIPSTONE, Material.BUBBLE_COLUMN, Material.SEAGRASS,
            Material.TALL_SEAGRASS, Material.KELP, Material.KELP_PLANT, Material.ICE);

    /** 맵 가장자리에서 이만큼은 띄웁니다. */
    private static final int EDGE_MARGIN = 24;

    private final Logger log;

    public SpawnLocator(Logger log) {
        this.log = log;
    }

    public CompletableFuture<List<Location>> find(World world, int count, int mapSize, int minDistance, int maxAttempts) {
        Search search = new Search(world, count, mapSize, minDistance, maxAttempts);
        search.next();
        return search.future;
    }

    private final class Search {
        final CompletableFuture<List<Location>> future = new CompletableFuture<>();
        final World world;
        final int count;
        final int maxAttempts;
        final int hardLimit;
        final SpawnPlanner planner;
        final List<SpawnPlanner.Point> points = new ArrayList<>();
        final List<Location> result = new ArrayList<>();
        double minDistance;
        int attempts;
        int totalChecks;

        Search(World world, int count, int mapSize, int minDistance, int maxAttempts) {
            this.world = world;
            this.count = count;
            this.maxAttempts = maxAttempts;
            this.minDistance = minDistance;
            this.hardLimit = Math.max(200, count * maxAttempts * 6);
            this.planner = new SpawnPlanner(new Random(), 0, 0, mapSize / 2 - (world.getGenerator() instanceof MushroomArena ? 5 : EDGE_MARGIN));
        }

        void next() {
            // 거리 조건은 청크를 불러오지 않고도 판단할 수 있으므로 반복문으로 빠르게 거릅니다.
            while (true) {
                if (result.size() >= count) {
                    future.complete(result);
                    return;
                }
                if (totalChecks++ > hardLimit) {
                    future.completeExceptionally(new IllegalStateException(
                            "안전한 스폰 지점을 충분히 찾지 못했습니다(" + result.size() + "/" + count + "). 맵이 대부분 바다일 수 있습니다."));
                    return;
                }
                if (attempts++ >= maxAttempts) {
                    attempts = 0;
                    minDistance *= 0.8;
                    log.info("스폰 자리가 부족해 최소 거리를 " + (int) minDistance + "블록으로 줄입니다.");
                }
                SpawnPlanner.Point candidate = planner.randomPoint();
                if (!SpawnPlanner.farEnough(points, candidate, minDistance)) {
                    continue;
                }
                world.getChunkAtAsync(candidate.x() >> 4, candidate.z() >> 4, true).whenComplete((chunk, error) -> {
                    if (error == null) {
                        Location safe = safeLocation(world, candidate);
                        if (safe != null) {
                            points.add(candidate);
                            result.add(safe);
                            attempts = 0;
                        }
                    }
                    next();
                });
                return;
            }
        }
    }

    /** (x, z) 지표면이 안전하면 그 위 위치를, 아니면 null을 돌려줍니다. */
    static Location safeLocation(World world, SpawnPlanner.Point p) {
        Block ground = world.getHighestBlockAt(p.x(), p.z(), HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (world.getGenerator() instanceof MushroomArena && ground.getY() != MushroomArena.FLOOR) return null;
        if (ground.getY() <= world.getMinHeight() || ground.isLiquid() || UNSAFE_GROUND.contains(ground.getType())) {
            return null;
        }
        if (ground.getBlockData() instanceof Waterlogged w && w.isWaterlogged()) {
            return null;
        }
        Block feet = ground.getRelative(BlockFace.UP);
        Block head = feet.getRelative(BlockFace.UP);
        if (!feet.isPassable() || feet.isLiquid() || !head.isPassable() || head.isLiquid()) {
            return null;
        }
        float yaw = (float) (Math.random() * 360.0 - 180.0);
        return new Location(world, p.x() + 0.5, ground.getY() + 1, p.z() + 0.5, yaw, 0f);
    }
}
