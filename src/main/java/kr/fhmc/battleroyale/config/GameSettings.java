package kr.fhmc.battleroyale.config;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

/**
 * config.yml 전체를 담는 설정 객체.
 * 값이 잘못되면 경고를 남기고 안전한 기본값을 씁니다.
 */
public final class GameSettings {

    private final JavaPlugin plugin;

    // 로비
    private String lobbyWorld;
    private Location lobbyLocation;
    private int minPlayers;

    // 진행 시간
    private int prepSeconds;
    private int killSeconds;
    private int endSeconds;
    private int reconnectSeconds;

    // 맵
    private String seed;
    private int mapSize;
    private double oreMultiplier;
    private TimeMode timeMode;
    private WeatherMode weatherMode;
    private Difficulty difficulty;

    // 랜덤 스폰
    private int spawnMinDistance;
    private int spawnMaxAttempts;

    // 자기장
    private double borderStartSize;
    private double borderDamageAmount;
    private double borderDamageBuffer;
    private List<BorderPhase> borderPhases;

    // 지급품
    private KitSettings kit;

    public GameSettings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** config.yml을 (다시) 읽어 들입니다. */
    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration c = plugin.getConfig();
        Logger log = plugin.getLogger();

        lobbyWorld = c.getString("lobby.world", "");
        lobbyLocation = c.getLocation("lobby.location");
        minPlayers = Math.max(1, c.getInt("lobby.min-players", 2));

        prepSeconds = Math.max(10, c.getInt("game.prep-seconds", 900));
        killSeconds = Math.max(10, c.getInt("game.kill-seconds", 1500));
        endSeconds = Math.max(3, c.getInt("game.end-seconds", 10));
        reconnectSeconds = Math.max(0, c.getInt("game.reconnect-seconds", 60));

        seed = c.getString("map.seed", "random");
        mapSize = Math.max(100, c.getInt("map.size", 1000));
        oreMultiplier = Math.max(0.0, c.getDouble("map.ore-multiplier", 1.0));
        timeMode = TimeMode.parse(c.getString("map.time", "day"), TimeMode.DAY);
        weatherMode = WeatherMode.parse(c.getString("map.weather", "clear"), WeatherMode.CLEAR);
        try {
            difficulty = Difficulty.valueOf(c.getString("map.difficulty", "normal").toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warning("map.difficulty 값이 올바르지 않아 normal을 사용합니다.");
            difficulty = Difficulty.NORMAL;
        }

        spawnMinDistance = Math.max(0, c.getInt("spawn.min-distance", 150));
        spawnMaxAttempts = Math.max(5, c.getInt("spawn.max-attempts", 40));

        borderStartSize = Math.max(0, c.getDouble("border.start-size", 0));
        borderDamageAmount = Math.max(0, c.getDouble("border.damage-amount", 1.0));
        borderDamageBuffer = Math.max(0, c.getDouble("border.damage-buffer", 0.0));
        borderPhases = loadPhases(c, log);

        kit = KitSettings.load(c.getConfigurationSection("kit"), log);
    }

    private static List<BorderPhase> loadPhases(ConfigurationSection c, Logger log) {
        List<BorderPhase> phases = new ArrayList<>();
        for (Map<?, ?> map : c.getMapList("border.phases")) {
            try {
                int wait = ((Number) map.get("wait")).intValue();
                double target = ((Number) map.get("target")).doubleValue();
                int shrink = ((Number) map.get("shrink")).intValue();
                phases.add(new BorderPhase(wait, target, shrink));
            } catch (RuntimeException e) {
                log.warning("border.phases 항목을 읽지 못해 건너뜁니다: " + map);
            }
        }
        return List.copyOf(phases);
    }

    /** 로비 위치를 저장합니다. */
    public void setLobbyLocation(Location location) {
        this.lobbyLocation = location.clone();
        plugin.getConfig().set("lobby.location", this.lobbyLocation);
        plugin.saveConfig();
    }

    /** 로비 월드. 설정값이 없거나 잘못되면 서버 기본 월드를 씁니다. */
    public World lobbyWorld() {
        if (lobbyLocation != null && lobbyLocation.getWorld() != null) {
            return lobbyLocation.getWorld();
        }
        if (lobbyWorld != null && !lobbyWorld.isBlank()) {
            World world = Bukkit.getWorld(lobbyWorld);
            if (world != null) {
                return world;
            }
        }
        return Bukkit.getWorlds().getFirst();
    }

    /** 로비 도착 위치 */
    public Location lobbySpawn() {
        if (lobbyLocation != null && lobbyLocation.getWorld() != null) {
            return lobbyLocation.clone();
        }
        return lobbyWorld().getSpawnLocation().add(0.5, 0, 0.5);
    }

    /** 이번 판에 쓸 시드. "random"이거나 숫자가 아니면 무작위 시드를 만듭니다. */
    public long resolveSeed() {
        if (seed != null && !seed.isBlank() && !seed.equalsIgnoreCase("random")) {
            try {
                return Long.parseLong(seed.trim());
            } catch (NumberFormatException e) {
                // 숫자가 아닌 문자열은 바닐라처럼 해시값을 시드로 씁니다.
                return seed.trim().hashCode();
            }
        }
        return new Random().nextLong();
    }

    /** 킬타임 시작 시 자기장 크기 */
    public double borderStartSize() {
        return borderStartSize > 0 ? borderStartSize : mapSize;
    }

    public int minPlayers() { return minPlayers; }
    public int prepSeconds() { return prepSeconds; }
    public int killSeconds() { return killSeconds; }
    public int endSeconds() { return endSeconds; }
    public int reconnectSeconds() { return reconnectSeconds; }
    public String seed() { return seed; }
    public int mapSize() { return mapSize; }
    public double oreMultiplier() { return oreMultiplier; }
    public TimeMode timeMode() { return timeMode; }
    public WeatherMode weatherMode() { return weatherMode; }
    public Difficulty difficulty() { return difficulty; }
    public int spawnMinDistance() { return spawnMinDistance; }
    public int spawnMaxAttempts() { return spawnMaxAttempts; }
    public double borderDamageAmount() { return borderDamageAmount; }
    public double borderDamageBuffer() { return borderDamageBuffer; }
    public List<BorderPhase> borderPhases() { return borderPhases; }
    public KitSettings kit() { return kit; }
}
