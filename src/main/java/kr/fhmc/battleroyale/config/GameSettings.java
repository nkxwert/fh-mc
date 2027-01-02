package kr.fhmc.battleroyale.config;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

/**
 * config.yml 전체를 담는 설정 객체.
 * 값이 잘못되면 경고를 남기고 안전한 기본값을 씁니다.
 * set으로 시작하는 메서드는 값을 검증한 뒤 즉시 파일에 저장하고, 변경 알림을 보냅니다(열린 GUI 갱신용).
 */
public final class GameSettings {
    private ModeRules modeCache;

    public ModeRules mode() {
        if (modeCache == null) modeCache = ModeRules.read(plugin.getConfig());
        return modeCache;
    }
    public void selectSoup(boolean value) {
        if (mode().soup() == value) return;
        var root = plugin.getConfig();
        root.set("game.soup", value);
        readProfile(root);
        plugin.saveConfig();
        notifyListeners();
    }
    public void option(String key, Object value) { put(ModeRules.prefix(mode().soup())+key,value); }

    // ── 값 범위(GUI와 검증에서 함께 사용) ──
    public static final int MAX_TEAMS = TeamColor.values().length;

    private final JavaPlugin plugin;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final KitSettings kit, soupKit;
    private final SupplySettings supply, soupSupply;

    // 로비
    private String lobbyWorld;
    private Location lobbyLocation;
    private int minPlayers;

    // 진행 시간
    private int prepSeconds;
    private int killSeconds;
    private int endSeconds;
    private boolean endFireworks;
    private int reconnectSeconds;
    private int returnSeconds;

    // 맵
    private String seed;
    private int mapSize;
    private double oreMultiplier;
    private boolean allowNether;
    private double oreDropMultiplier;
    private SwapMode swapMode;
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
    private double borderBaseDamage;
    private int borderWarningDistance;
    private int borderWarningSeconds;
    private boolean borderOutsideAlert;
    private List<BorderPhase> borderPhases;

    // 팀
    private TeamMode teamMode;
    private int teamCount;
    private int teamSize;
    private TeamAssignment teamAssignment;
    private List<TeamColor> teamColors;
    private boolean teamChat;
    private boolean friendlyFire;

    // 특수 규칙과 수치 규칙
    private Set<String> enabledModifiers;
    private double attackSpeed;
    private double furnaceSpeed;
    private int randomEventSeconds;
    private boolean topEnabled;
    private boolean topInKill;
    private int topCooldown;
    private int topMaxUses;
    private int kdMinGames;
    private int leaderboardRefreshSeconds;

    public GameSettings(JavaPlugin plugin) {
        this.plugin = plugin;
        this.soupKit = new KitSettings(new File(plugin.getDataFolder(), "kit-soup.yml"), plugin.getLogger(), this::notifyListeners);
        this.kit = new KitSettings(new File(plugin.getDataFolder(), "kit.yml"), plugin.getLogger(), this::notifyListeners);
        this.soupSupply = new SupplySettings(new File(plugin.getDataFolder(), "supply-soup.yml"), plugin.getLogger(), this::notifyListeners);
        this.supply = new SupplySettings(new File(plugin.getDataFolder(), "supply.yml"), plugin.getLogger(), this::notifyListeners);
    }

    /** 설정이 바뀔 때마다 실행할 작업을 등록합니다. */
    public void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        modeCache = null;
        listeners.forEach(Runnable::run);
    }

    // ───────────────────────── 읽기 ─────────────────────────

    /** config.yml과 두 모드의 지급품을 (다시) 읽어 들입니다. */
    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration c = plugin.getConfig();
        Logger log = plugin.getLogger();

        lobbyWorld = c.getString("lobby.world", "");
        lobbyLocation = c.getLocation("lobby.location");
        minPlayers = clamp(c.getInt("lobby.min-players", 2), 1, 1000);

        readProfile(c);
        kdMinGames = clamp(c.getInt("stats.kd-min-games", 5), 1, 1000);
        leaderboardRefreshSeconds = clamp(c.getInt("stats.leaderboard-refresh-seconds", 300), 30, 3600);
        supply.load();
        soupSupply.loadOrCopy(supply);

        if (kit.load(c.getConfigurationSection("kit"))) {
            c.set("kit", null);
            plugin.saveConfig();
        }
        soupKit.loadOrCopy(kit);
        notifyListeners();
    }

    private static boolean scoped(String path) {
        if (path.equals("game.soup") || path.startsWith("rules.battle.") || path.startsWith("rules.soup.")) return false;
        return path.startsWith("game.") || path.startsWith("map.") || path.startsWith("spawn.")
                || path.startsWith("teams.") || path.startsWith("border.") || path.startsWith("rules.");
    }

    private void readProfile(FileConfiguration root) {
        if (!root.isConfigurationSection("soup-profile")) {
            var profile = root.createSection("soup-profile");
            root.getValues(true).forEach((path, value) -> {
                if (scoped(path) && !(value instanceof ConfigurationSection)) profile.set(path, value);
            });
            plugin.saveConfig();
        }
        ConfigurationSection c = root.getBoolean("game.soup") ? root.getConfigurationSection("soup-profile") : root;
        Logger log = plugin.getLogger();
        prepSeconds = clamp(c.getInt("game.prep-seconds", 900), 10, 86400);
        killSeconds = clamp(c.getInt("game.kill-seconds", 1500), 10, 86400);
        endSeconds = clamp(c.getInt("game.end-seconds", 10), 0, 3600);
        endFireworks = c.getBoolean("game.end-fireworks", true);
        reconnectSeconds = clamp(c.getInt("game.reconnect-seconds", 60), 0, 86400);
        returnSeconds = clamp(c.getInt("game.return-seconds", 3), 0, 600);

        seed = c.getString("map.seed", "random");
        mapSize = clamp(c.getInt("map.size", 1000), 100, 60000);
        oreMultiplier = clamp(c.getDouble("map.ore-multiplier", 1.0), 0.0, 100.0);
        allowNether = c.getBoolean("map.nether", false);
        oreDropMultiplier = clamp(c.getDouble("map.ore-drop-multiplier", 1.0), 1.0, 100.0);
        // 0.2.1 이전: 특수 규칙 spear_swap + spear-swap-only 를 하나로 합침
        SwapMode legacy = c.getStringList("rules.modifiers").contains("spear_swap")
                ? (c.getBoolean("rules.spear-swap-only", false) ? SwapMode.SPEAR : SwapMode.ALL) : SwapMode.OFF;
        swapMode = SwapMode.parse(c.getString("rules.swap-mode", legacy.name()), legacy);
        timeMode = parseEnum(TimeMode.class, c.getString("map.time"), TimeMode.DAY);
        weatherMode = parseEnum(WeatherMode.class, c.getString("map.weather"), WeatherMode.CLEAR);
        difficulty = parseEnum(Difficulty.class, c.getString("map.difficulty"), Difficulty.NORMAL);

        spawnMinDistance = clamp(c.getInt("spawn.min-distance", 150), 0, 30000);
        spawnMaxAttempts = clamp(c.getInt("spawn.max-attempts", 40), 5, 1000);

        borderStartSize = clamp(c.getDouble("border.start-size", 0), 0, 60000);
        borderDamageAmount = clamp(c.getDouble("border.damage-amount", 1.0), 0, 1000);
        borderDamageBuffer = clamp(c.getDouble("border.damage-buffer", 0.0), 0, 30000);
        borderBaseDamage = clamp(c.getDouble("border.base-damage", 0.0), 0, 1000);
        borderWarningDistance = clamp(c.getInt("border.warning-distance", 8), 0, 30000);
        borderWarningSeconds = clamp(c.getInt("border.warning-seconds", 15), 0, 3600);
        borderOutsideAlert = c.getBoolean("border.outside-alert", true);
        borderPhases = loadPhases(c, log);

        teamMode = parseEnum(TeamMode.class, c.getString("teams.mode"), TeamMode.SOLO);
        teamCount = clamp(c.getInt("teams.count", 4), 2, MAX_TEAMS);
        teamSize = clamp(c.getInt("teams.size", 2), 1, 1000);
        teamAssignment = parseEnum(TeamAssignment.class, c.getString("teams.assignment"), TeamAssignment.AUTO);
        teamColors = loadTeamColors(c.getStringList("teams.colors"));
        teamChat = c.getBoolean("teams.chat", true);
        friendlyFire = c.getBoolean("teams.friendly-fire", false);

        enabledModifiers = new LinkedHashSet<>(c.getStringList("rules.modifiers"));
        attackSpeed = clamp(c.getDouble("rules.attack-speed", 4.0), 0.5, 1024);
        furnaceSpeed = clamp(c.getDouble("rules.furnace-speed", 1.0), 0.5, 200);
        randomEventSeconds = clamp(c.getInt("rules.random-event-seconds", 180), 30, 86400);
        topEnabled = c.getBoolean("rules.top.enabled", true);
        topInKill = c.getBoolean("rules.top.kill-phase", false);
        topCooldown = clamp(c.getInt("rules.top.cooldown-seconds", 30), 0, 86400);
        topMaxUses = clamp(c.getInt("rules.top.max-uses", 0), 0, 9999);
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

    /** 저장된 팀 색 목록을 읽고, 부족하면 쓰지 않은 색으로 채워 항상 16개를 유지합니다. */
    private static List<TeamColor> loadTeamColors(List<String> names) {
        List<TeamColor> colors = new ArrayList<>();
        for (String name : names) {
            TeamColor color = parseEnum(TeamColor.class, name, null);
            if (color != null) {
                colors.add(color);
            }
        }
        for (TeamColor color : TeamColor.values()) {
            if (colors.size() >= MAX_TEAMS) {
                break;
            }
            if (!colors.contains(color)) {
                colors.add(color);
            }
        }
        return colors.subList(0, MAX_TEAMS);
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    // ───────────────────────── 저장 ─────────────────────────

    private void put(String path, Object value) {
        if (scoped(path) && mode().soup()) path = "soup-profile." + path;
        plugin.getConfig().set(path, value);
        plugin.saveConfig();
        notifyListeners();
    }

    private static String lower(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    public void setLobbyLocation(Location location) {
        this.lobbyLocation = location.clone();
        put("lobby.location", this.lobbyLocation);
    }

    public void setMinPlayers(int value) {
        minPlayers = clamp(value, 1, 1000);
        put("lobby.min-players", minPlayers);
    }

    public void setPrepSeconds(int value) {
        prepSeconds = clamp(value, 10, 86400);
        put("game.prep-seconds", prepSeconds);
    }

    public void setKillSeconds(int value) {
        killSeconds = clamp(value, 10, 86400);
        put("game.kill-seconds", killSeconds);
    }

    public void setEndSeconds(int value) {
        endSeconds = clamp(value, 0, 3600);
        put("game.end-seconds", endSeconds);
    }

    public void setEndFireworks(boolean value) {
        endFireworks = value;
        put("game.end-fireworks", value);
    }

    public void setReconnectSeconds(int value) {
        reconnectSeconds = clamp(value, 0, 86400);
        put("game.reconnect-seconds", reconnectSeconds);
    }

    /** 0이면 되돌리지 않음 */
    public void setReturnSeconds(int value) {
        returnSeconds = clamp(value, 0, 600);
        put("game.return-seconds", returnSeconds);
    }

    /** "random" 또는 시드 값 */
    public void setSeed(String value) {
        seed = value == null || value.isBlank() ? "random" : value.trim();
        put("map.seed", seed);
    }

    public void setMapSize(int value) {
        mapSize = clamp(value, 100, 60000);
        put("map.size", mapSize);
    }

    public void setOreDropMultiplier(double value) {
        oreDropMultiplier = clamp(value, 1.0, 100.0);
        put("map.ore-drop-multiplier", oreDropMultiplier);
    }

    public void setSwapMode(SwapMode value) {
        swapMode = value;
        put("rules.swap-mode", value.name().toLowerCase());
    }

    /** 로비 위치를 지우면 로비 월드의 스폰을 씁니다. */
    public void clearLobbyLocation() {
        this.lobbyLocation = null;
        put("lobby.location", null);
    }

    public void setAllowNether(boolean value) {
        allowNether = value;
        put("map.nether", value);
    }

    public void setOreMultiplier(double value) {
        oreMultiplier = clamp(value, 0.0, 100.0);
        put("map.ore-multiplier", oreMultiplier);
    }

    public void setTimeMode(TimeMode value) {
        timeMode = value;
        put("map.time", lower(value));
    }

    public void setWeatherMode(WeatherMode value) {
        weatherMode = value;
        put("map.weather", lower(value));
    }

    public void setDifficulty(Difficulty value) {
        difficulty = value;
        put("map.difficulty", lower(value));
    }

    public void setSpawnMinDistance(int value) {
        spawnMinDistance = clamp(value, 0, 30000);
        put("spawn.min-distance", spawnMinDistance);
    }

    /** 0이면 맵 크기와 같음 */
    public void setBorderStartSize(double value) {
        borderStartSize = clamp(value, 0, 60000);
        put("border.start-size", borderStartSize);
    }

    public void setBorderDamageAmount(double value) {
        borderDamageAmount = clamp(value, 0, 1000);
        put("border.damage-amount", borderDamageAmount);
    }

    public void setBorderDamageBuffer(double value) {
        borderDamageBuffer = clamp(value, 0, 30000);
        put("border.damage-buffer", borderDamageBuffer);
    }

    public void setBorderBaseDamage(double value) {
        borderBaseDamage = clamp(value, 0, 1000);
        put("border.base-damage", borderBaseDamage);
    }

    public void setBorderWarningDistance(int value) {
        borderWarningDistance = clamp(value, 0, 30000);
        put("border.warning-distance", borderWarningDistance);
    }

    public void setBorderWarningSeconds(int value) {
        borderWarningSeconds = clamp(value, 0, 3600);
        put("border.warning-seconds", borderWarningSeconds);
    }

    public void setBorderOutsideAlert(boolean value) {
        borderOutsideAlert = value;
        put("border.outside-alert", value);
    }

    public void setBorderPhases(List<BorderPhase> phases) {
        borderPhases = List.copyOf(phases);
        List<Map<String, Object>> list = new ArrayList<>();
        for (BorderPhase p : borderPhases) {
            list.add(Map.of("wait", p.waitSeconds(), "target", p.targetSize(), "shrink", p.shrinkSeconds()));
        }
        put("border.phases", list);
    }

    public void setTeamMode(TeamMode value) {
        teamMode = value;
        put("teams.mode", lower(value));
    }

    public void setTeamCount(int value) {
        teamCount = clamp(value, 2, MAX_TEAMS);
        put("teams.count", teamCount);
    }

    public void setTeamSize(int value) {
        teamSize = clamp(value, 1, 1000);
        put("teams.size", teamSize);
    }

    public void setTeamAssignment(TeamAssignment value) {
        teamAssignment = value;
        put("teams.assignment", lower(value));
    }

    /** index번 팀(0부터)의 색을 바꿉니다. 다른 팀이 쓰던 색이면 서로 맞바꿉니다. */
    public void setTeamColor(int index, TeamColor color) {
        List<TeamColor> colors = new ArrayList<>(teamColors);
        int other = colors.indexOf(color);
        if (other >= 0 && other != index) {
            colors.set(other, colors.get(index));
        }
        colors.set(index, color);
        teamColors = List.copyOf(colors);
        put("teams.colors", teamColors.stream().map(GameSettings::lower).toList());
    }

    public void setTeamChat(boolean value) {
        teamChat = value;
        put("teams.chat", value);
    }

    public void setFriendlyFire(boolean value) {
        friendlyFire = value;
        put("teams.friendly-fire", value);
    }

    /** 특수 규칙 켜기/끄기 */
    public void setModifierEnabled(String id, boolean enabled) {
        Set<String> next = new LinkedHashSet<>(enabledModifiers);
        if (enabled) {
            next.add(id);
        } else {
            next.remove(id);
        }
        enabledModifiers = next;
        put("rules.modifiers", new ArrayList<>(next));
    }

    public void setAttackSpeed(double value) {
        attackSpeed = clamp(value, 0.5, 1024);
        put("rules.attack-speed", attackSpeed);
    }

    public void setFurnaceSpeed(double value) {
        furnaceSpeed = clamp(value, 0.5, 200);
        put("rules.furnace-speed", furnaceSpeed);
    }

    public void setRandomEventSeconds(int value) {
        randomEventSeconds = clamp(value, 30, 86400);
        put("rules.random-event-seconds", randomEventSeconds);
    }

    public void setTopEnabled(boolean value) {
        topEnabled = value;
        put("rules.top.enabled", value);
    }

    public void setTopInKill(boolean value) {
        topInKill = value;
        put("rules.top.kill-phase", value);
    }

    public void setTopCooldown(int value) {
        topCooldown = clamp(value, 0, 86400);
        put("rules.top.cooldown-seconds", topCooldown);
    }

    /** 0이면 무제한 */
    public void setTopMaxUses(int value) {
        topMaxUses = clamp(value, 0, 9999);
        put("rules.top.max-uses", topMaxUses);
    }

    // ───────────────────────── 계산된 값 ─────────────────────────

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

    public boolean isRandomSeed() {
        return seed == null || seed.isBlank() || seed.equalsIgnoreCase("random");
    }

    /** 이번 판에 쓸 시드. "random"이면 무작위, 숫자가 아니면 바닐라처럼 문자열 해시를 씁니다. */
    public long resolveSeed() {
        if (isRandomSeed()) {
            return new Random().nextLong();
        }
        try {
            return Long.parseLong(seed.trim());
        } catch (NumberFormatException e) {
            return seed.trim().hashCode();
        }
    }

    /** 킬타임 시작 시 자기장 크기 */
    public double borderStartSize() {
        return borderStartSize > 0 ? borderStartSize : mapSize;
    }

    /** 설정에 저장된 원래 값(0 = 맵 크기) */
    public double rawBorderStartSize() {
        return borderStartSize;
    }

    // ───────────────────────── 조회 ─────────────────────────

    public int minPlayers() { return minPlayers; }
    public int prepSeconds() { return prepSeconds; }
    public int killSeconds() { return killSeconds; }
    /** 0이면 관리자가 끝낼 때까지 종료 화면 유지 */
    public int endSeconds() { return endSeconds; }
    public boolean endFireworks() { return endFireworks; }
    public int reconnectSeconds() { return reconnectSeconds; }
    public int returnSeconds() { return returnSeconds; }
    public String seed() { return seed; }
    public int mapSize() { return mapSize; }
    public double oreMultiplier() { return oreMultiplier; }
    public boolean allowNether() { return allowNether; }
    public double oreDropMultiplier() { return oreDropMultiplier; }
    public SwapMode swapMode() { return swapMode; }
    public boolean hasLobbyLocation() { return lobbyLocation != null; }
    public TimeMode timeMode() { return timeMode; }
    public WeatherMode weatherMode() { return weatherMode; }
    public Difficulty difficulty() { return difficulty; }
    public int spawnMinDistance() { return spawnMinDistance; }
    public int spawnMaxAttempts() { return spawnMaxAttempts; }
    public double borderDamageAmount() { return borderDamageAmount; }
    public double borderDamageBuffer() { return borderDamageBuffer; }
    public double borderBaseDamage() { return borderBaseDamage; }
    public int borderWarningDistance() { return borderWarningDistance; }
    public int borderWarningSeconds() { return borderWarningSeconds; }
    public boolean borderOutsideAlert() { return borderOutsideAlert; }
    public List<BorderPhase> borderPhases() { return borderPhases; }
    public TeamMode teamMode() { return teamMode; }
    public int teamCount() { return teamCount; }
    public int teamSize() { return teamSize; }
    public TeamAssignment teamAssignment() { return teamAssignment; }
    public List<TeamColor> teamColors() { return teamColors; }
    public boolean teamChat() { return teamChat; }
    public boolean friendlyFire() { return friendlyFire; }
    public KitSettings kit() { return kit(mode().soup()); }
    public KitSettings kit(boolean soup) { return soup ? soupKit : kit; }
    public SupplySettings supply() { return supply(mode().soup()); }
    public SupplySettings supply(boolean soup) { return soup ? soupSupply : supply; }
    public Set<String> enabledModifiers() { return Set.copyOf(enabledModifiers); }
    public boolean isModifierEnabled(String id) { return enabledModifiers.contains(id); }
    public double attackSpeed() { return attackSpeed; }
    public boolean topEnabled() { return topEnabled; }
    public boolean topInKill() { return topInKill; }
    public int topCooldown() { return topCooldown; }
    public int topMaxUses() { return topMaxUses; }
    public double furnaceSpeed() { return furnaceSpeed; }
    public int randomEventSeconds() { return randomEventSeconds; }
    /** K/D 순위에 오르기 위한 최소 판 수 */
    public int kdMinGames() { return kdMinGames; }
    public int leaderboardRefreshSeconds() { return leaderboardRefreshSeconds; }

    /** 로비 순위판 위치(없으면 null). id는 wins/kills/kd */
    public Location leaderboardLocation(String id) {
        return plugin.getConfig().getLocation("leaderboards." + id);
    }

    /** 순위판 위치 저장(null이면 삭제) */
    public void setLeaderboardLocation(String id, Location location) {
        put("leaderboards." + id, location);
    }
}
