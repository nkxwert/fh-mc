package kr.fhmc.battleroyale.world;

import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.config.GameSettings;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 판마다 쓰는 게임 월드를 만들고 지웁니다.
 * 월드 이름은 항상 {@link #PREFIX}로 시작하므로, 서버가 비정상 종료되어 남은 월드도 다음 실행 때 정리됩니다.
 */
public final class GameWorldManager {

    public static final String PREFIX = "br_game_";

    private final Plugin plugin;
    private World current;
    /** 지옥 허용일 때만 있는 그 판 전용 지옥 */
    private World nether;

    public GameWorldManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public World current() {
        return current;
    }

    public World nether() {
        return nether;
    }

    /** 게임 월드(지상 또는 그 판의 지옥)인지 */
    public boolean isGameWorld(World world) {
        return world != null && ((current != null && Worlds.same(world, current))
                || (nether != null && Worlds.same(world, nether)));
    }

    /** 지상 월드 상태를 지옥에 맞춥니다(매초): 자기장은 1/8 크기, 주요 게임룰은 같게. */
    public void syncNether() {
        if (current == null || nether == null) {
            return;
        }
        for (var rule : List.of(GameRules.PVP, GameRules.FALL_DAMAGE, GameRules.NATURAL_HEALTH_REGENERATION, GameRules.KEEP_INVENTORY)) {
            Boolean value = current.getGameRuleValue(rule);
            if (value != null && !value.equals(nether.getGameRuleValue(rule))) {
                nether.setGameRule(rule, value);
            }
        }
        WorldBorder from = current.getWorldBorder();
        WorldBorder to = nether.getWorldBorder();
        to.setCenter(from.getCenter().getX() / 8, from.getCenter().getZ() / 8);
        double target = Math.max(1, from.getSize() / 8);
        if (Math.abs(to.getSize() - target) > 0.01) {
            to.changeSize(target, 20); // 1초 동안 부드럽게
        }
        to.setDamageAmount(from.getDamageAmount());
        to.setDamageBuffer(from.getDamageBuffer());
        to.setWarningDistance(from.getWarningDistance());
        to.setWarningTimeTicks(from.getWarningTimeTicks());
    }

    /** 설정대로 새 게임 월드를 만듭니다. (메인 스레드에서 호출, 수 초 걸릴 수 있음) */
    public World create(GameSettings settings, kr.fhmc.battleroyale.config.ModeRules mode) {
        long seed = settings.resolveSeed();
        String name = PREFIX + System.currentTimeMillis();

        WorldCreator creator = new WorldCreator(name)
                .seed(seed)
                .environment(World.Environment.NORMAL)
                .type(WorldType.NORMAL)
                .generateStructures(!mode.arena());
        if (mode.arena()) {
            creator.generator(new MushroomArena());
        } else if (settings.oreMultiplier() != 1.0) {
            creator.generator(new GameChunkGenerator(List.of(new OrePopulator(settings.oreMultiplier()))));
        }

        World world = creator.createWorld();
        if (world == null) {
            throw new IllegalStateException("게임 월드를 만들지 못했습니다.");
        }
        world.setAutoSave(false);
        world.setDifficulty(settings.difficulty());
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.KEEP_INVENTORY, false);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false); // 사망 메시지는 플러그인이 직접 출력
        world.setGameRule(GameRules.LOCATOR_BAR, false);         // 위치 표시 막대로 적 위치가 드러나지 않게
        world.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, settings.allowNether());
        world.setGameRule(GameRules.SPECTATORS_GENERATE_CHUNKS, false);
        settings.timeMode().apply(world);
        settings.weatherMode().apply(world);

        WorldBorder border = world.getWorldBorder();
        border.setCenter(0.5, 0.5);
        border.setSize(mode.mapSize(settings.mapSize()));
        border.setDamageAmount(settings.borderDamageAmount());
        border.setDamageBuffer(settings.borderDamageBuffer());
        border.setWarningDistance(settings.borderWarningDistance());
        border.setWarningTimeTicks(settings.borderWarningSeconds() * 20);

        plugin.getLogger().info("게임 월드 생성 완료: " + name + " (시드 " + seed + ")");
        current = world;
        nether = null;
        if (settings.allowNether()) {
            nether = new WorldCreator(name + "_nether").seed(seed).environment(World.Environment.NETHER).createWorld();
            if (nether == null) {
                plugin.getLogger().warning("지옥을 만들지 못했습니다. 이번 판은 지옥 없이 진행합니다.");
                world.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, false);
            } else {
                nether.setAutoSave(false);
                nether.setDifficulty(settings.difficulty());
                nether.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
                nether.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
                nether.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
                nether.setGameRule(GameRules.LOCATOR_BAR, false);
                nether.setGameRule(GameRules.SPECTATORS_GENERATE_CHUNKS, false);
                nether.getWorldBorder().setSize(Math.max(1, mode.mapSize(settings.mapSize()) / 8.0));
                syncNether();
                plugin.getLogger().info("게임 지옥 생성 완료: " + nether.getName());
            }
        }
        return world;
    }

    /**
     * 현재 게임 월드를 언로드하고 폴더를 지웁니다.
     * 호출 전에 월드 안의 플레이어를 모두 내보내야 합니다.
     */
    public void deleteCurrent() {
        World world = current;
        World hell = nether;
        current = null;
        nether = null;
        if (hell != null) {
            unloadAndDelete(hell);
        }
        if (world != null) {
            unloadAndDelete(world);
        }
    }

    private void unloadAndDelete(World world) {
        // 혹시 남아 있는 사람은 기본 월드로 내보냅니다.
        world.getPlayers().forEach(p -> p.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation()));
        Path path = world.getWorldPath();
        String name = world.getName();
        if (!Bukkit.unloadWorld(world, false)) {
            plugin.getLogger().warning("게임 월드를 언로드하지 못했습니다: " + name + " (폴더 삭제는 다음 서버 시작 때 시도합니다)");
            return;
        }
        plugin.getLogger().info("게임 월드를 삭제합니다: " + name);
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> deleteFolder(path));
        } else {
            deleteFolder(path); // 서버 종료 중에는 바로 지웁니다.
        }
    }

    /** 서버 시작 시 이전 실행에서 남은 게임 월드 폴더를 정리합니다. */
    public void cleanupLeftovers() {
        Path container = Bukkit.getWorldContainer().toPath();
        try (Stream<Path> stream = Files.walk(container, 4)) {
            List<Path> leftovers = stream
                    .filter(Files::isDirectory)
                    .filter(p -> p.getFileName() != null && p.getFileName().toString().startsWith(PREFIX))
                    .filter(p -> Bukkit.getWorlds().stream().noneMatch(w -> w.getWorldPath().equals(p)))
                    .toList();
            for (Path p : leftovers) {
                plugin.getLogger().info("남아 있던 게임 월드 폴더를 삭제합니다: " + container.relativize(p));
                deleteFolder(p);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("남은 게임 월드를 정리하지 못했습니다: " + e.getMessage());
        }
    }

    private void deleteFolder(Path path) {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // 남은 파일은 다음 정리 때 다시 시도합니다.
                }
            });
        } catch (IOException e) {
            plugin.getLogger().warning("월드 폴더 삭제 실패: " + path + " - " + e.getMessage());
        }
    }
}
