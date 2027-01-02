package kr.fhmc.battleroyale.preset;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/** 프리셋 저장·불러오기(설정 파일과 연결) */
public final class PresetManager {

    private final JavaPlugin plugin;
    private final GameSettings settings;
    private final PresetStore store;
    private final File kitFile;
    private final File supplyFile;
    /** 지급품·보급 상자 편집 창이 열려 있는지(열려 있으면 불러오기 금지) */
    private final BooleanSupplier itemEditorBusy;

    public PresetManager(JavaPlugin plugin, GameSettings settings, BooleanSupplier itemEditorBusy) {
        this.plugin = plugin;
        this.settings = settings;
        this.itemEditorBusy = itemEditorBusy;
        this.store = new PresetStore(new File(plugin.getDataFolder(), "presets"));
        this.kitFile = new File(plugin.getDataFolder(), "kit.yml");
        this.supplyFile = new File(plugin.getDataFolder(), "supply.yml");
    }

    public List<PresetStore.Preset> list() {
        return store.list();
    }

    public Optional<PresetStore.Preset> get(String name) {
        return store.get(name);
    }

    public boolean exists(String name) {
        return store.exists(name);
    }

    /** 현재 설정 전체(지급품·보급 상자 포함)를 저장합니다. */
    public void save(String name) throws IOException {
        store.save(PresetNames.normalize(name), plugin.getConfig(), kitFile, supplyFile, System.currentTimeMillis());
    }

    /** 프리셋을 불러와 설정에 적용합니다(진행 중인 판에는 영향 없음). */
    public void load(String name) throws IOException {
        if (itemEditorBusy.getAsBoolean()) {
            throw new IllegalStateException("누군가 지급품이나 보급 상자를 편집하고 있어 지금은 불러올 수 없습니다.");
        }
        PresetStore.Preset preset = store.get(name)
                .orElseThrow(() -> new IllegalArgumentException("'" + name + "' 프리셋이 없습니다."));
        store.apply(preset, plugin.getConfig(), kitFile, supplyFile);
        plugin.saveConfig();
        settings.load();
    }

    public boolean delete(String name) {
        return store.delete(name);
    }

    /**
     * 처음 실행할 때(presets 폴더가 없을 때)만 기본 프리셋 3개를 만듭니다.
     * 기본 프리셋은 지급품·보급 상자를 담지 않아서, 불러와도 지금 지급품은 그대로입니다.
     */
    public void createDefaultsIfMissing() {
        if (store.dir().exists()) {
            return;
        }
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) {
                return;
            }
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            long now = System.currentTimeMillis();
            store.save("표준", defaults, null, null, now);

            defaults.set("game.prep-seconds", 300);
            defaults.set("game.kill-seconds", 600);
            defaults.set("map.size", 600);
            defaults.set("spawn.min-distance", 100);
            defaults.set("border.phases", List.of(
                    Map.of("wait", 30, "target", 400, "shrink", 120),
                    Map.of("wait", 60, "target", 200, "shrink", 120),
                    Map.of("wait", 60, "target", 50, "shrink", 90)));
            store.save("빠른 판", defaults, null, null, now);

            defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(
                    plugin.getResource("config.yml"), StandardCharsets.UTF_8));
            defaults.set("rules.modifiers", List.of("no_regen", "golden_head", "auto_smelt"));
            store.save("UHC", defaults, null, null, now);
            plugin.getLogger().info("기본 프리셋(표준, 빠른 판, UHC)을 만들었습니다.");
        } catch (IOException e) {
            plugin.getLogger().warning("기본 프리셋을 만들지 못했습니다: " + e.getMessage());
        }
    }

    /**
     * 프리셋 요약(아이콘 설명용).
     *
     * @param modifierName 규칙 id → 표시 이름
     */
    public static List<String> summary(PresetStore.Preset preset, Function<String, String> modifierName) {
        ConfigurationSection c = preset.config();
        var mode = kr.fhmc.battleroyale.config.ModeRules.read(c);
        if (mode.soup() && c.isConfigurationSection("soup-profile")) c = c.getConfigurationSection("soup-profile");
        int seconds = mode.soup() ? mode.duration() : c.getInt("game.kill-seconds",1500);
        List<String> lines = new ArrayList<>();
        boolean team = "team".equalsIgnoreCase(c.getString("teams.mode", "solo"));
        lines.add("방식: <white>" + (team ? c.getInt("teams.count", 4) + "팀 × " + c.getInt("teams.size", 2) + "명" : "개인전"));
        lines.add("광물 시간 <white>" + TimeFormat.korean(c.getInt("game.prep-seconds", 900))
                + "</white> · 킬타임 <white>" + (mode.survival() ? "무제한 · 최후 생존전" : seconds == 0 ? "무제한" : TimeFormat.korean(seconds)));
        lines.add("맵 <white>" + mode.mapSize(c.getInt("map.size", 1000)) + "</white> · 자기장 단계 <white>"
                + c.getMapList("border.phases").size() + "개");
        List<String> rules = c.getStringList("rules.modifiers").stream().map(modifierName).toList();
        lines.add("특수 규칙: <white>" + (rules.isEmpty() ? "없음" : String.join(", ", rules)));
        double attack = c.getDouble("rules.attack-speed", 4.0);
        double furnace = c.getDouble("rules.furnace-speed", 1.0);
        if (attack != 4.0 || furnace != 1.0) {
            lines.add("공격 속도 <white>" + fmt(attack) + "</white> · 화로 <white>" + fmt(furnace) + "배");
        }
        lines.add("지급품: " + (preset.hasKit() ? "<green>포함" : "<gray>포함 안 함(현재 유지)")
                + "<gray> · 보급 상자: " + (preset.hasSupply() ? "<green>포함" : "<gray>현재 유지"));
        return lines;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
