package kr.fhmc.battleroyale.preset;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 프리셋 파일 저장소. presets/이름.yml 한 개가 프리셋 하나입니다.
 * <pre>
 * name:     프리셋 이름(파일 이름보다 우선)
 * saved-at: 저장 시각(epoch 밀리초)
 * config:   config.yml의 판 구성 항목(game, map, spawn, border, teams, rules)
 * kit:      kit.yml 내용(없으면 불러올 때 지급품은 그대로)
 * supply:   supply.yml 내용(없으면 불러올 때 보급 상자는 그대로)
 * </pre>
 * 로비 위치, 순위판 위치, 전적 설정처럼 서버 환경에 속한 값은 담지 않습니다.
 * <p>
 * 서버의 파일 이름 인코딩이 한글을 쓸 수 없는 경우(로케일이 C/POSIX인 리눅스 등)에는
 * 파일 이름을 preset_16진수.yml로 저장하고, 실제 이름은 파일 안의 name 항목으로 구분합니다.
 */
public final class PresetStore {

    /** 프리셋에 담는 config.yml 항목 */
    public static final List<String> CONFIG_SECTIONS = List.of("game", "map", "spawn", "border", "teams", "rules", "soup-profile");

    private final File dir;

    public PresetStore(File dir) {
        this.dir = dir;
    }

    public File dir() {
        return dir;
    }

    public boolean exists(String name) {
        return find(name).isPresent();
    }

    /** 저장된 프리셋(이름순) */
    public List<Preset> list() {
        List<Preset> list = new ArrayList<>();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) {
            return list;
        }
        for (File f : files) {
            String fileName = f.getName().substring(0, f.getName().length() - 4);
            read(f).ifPresent(yaml -> list.add(new Preset(yaml.getString("name", fileName), yaml)));
        }
        list.sort(Comparator.comparing(p -> p.name().toLowerCase(Locale.ROOT)));
        return list;
    }

    public Optional<Preset> get(String name) {
        return find(name).flatMap(f -> read(f).map(yaml -> new Preset(name, yaml)));
    }

    /** 이름으로 파일 찾기: 기본 파일 이름 → 없으면 파일 안의 name 항목이 같은 파일(직접 만든 파일 등) */
    private Optional<File> find(String name) {
        File f = file(name);
        if (f.exists()) {
            return Optional.of(f);
        }
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files != null) {
            for (File other : files) {
                Optional<YamlConfiguration> yaml = read(other);
                if (yaml.isPresent() && name.equals(yaml.get().getString("name"))) {
                    return Optional.of(other);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 현재 설정을 프리셋으로 저장합니다(같은 이름이면 덮어씀).
     *
     * @param kitFile    null이면 지급품을 담지 않음
     * @param supplyFile null이면 보급 상자를 담지 않음
     */
    public void save(String name, ConfigurationSection config, File kitFile, File supplyFile, long now) throws IOException {
        YamlConfiguration out = new YamlConfiguration();
        out.options().setHeader(List.of("배틀로얄 프리셋: " + name, "관리자 GUI의 프리셋 메뉴나 /br 프리셋 으로 불러옵니다."));
        out.set("name", name);
        out.set("saved-at", now);
        for (String key : CONFIG_SECTIONS) {
            ConfigurationSection src = config.getConfigurationSection(key);
            if (src != null) {
                copy(src, out.createSection("config." + key));
            }
        }
        if (kitFile != null && kitFile.exists()) {
            copy(YamlConfiguration.loadConfiguration(kitFile), out.createSection("kit"));
            File soup = new File(kitFile.getParentFile(), "kit-soup.yml");
            if (soup.exists()) copy(YamlConfiguration.loadConfiguration(soup), out.createSection("soup-kit"));
        }
        if (supplyFile != null && supplyFile.exists()) {
            copy(YamlConfiguration.loadConfiguration(supplyFile), out.createSection("supply"));
            File soup = new File(supplyFile.getParentFile(), "supply-soup.yml");
            if (soup.exists()) copy(YamlConfiguration.loadConfiguration(soup), out.createSection("soup-supply"));
        }
        dir.mkdirs();
        File target = find(name).orElse(file(name)); // 덮어쓸 때는 원래 파일에
        out.save(target);
    }

    /**
     * 프리셋 내용을 설정에 덮어씁니다. config는 호출한 쪽에서 저장합니다.
     * 프리셋에 없는 항목(예: 기본 프리셋의 지급품)은 그대로 둡니다.
     */
    public void apply(Preset preset, ConfigurationSection config, File kitFile, File supplyFile) throws IOException {
        YamlConfiguration yaml = preset.yaml();
        for (String key : CONFIG_SECTIONS) {
            ConfigurationSection src = yaml.getConfigurationSection("config." + key);
            if (src != null) {
                config.set(key, null);
                copy(src, config.createSection(key));
            }
        }
        writeSection(yaml.getConfigurationSection("kit"), kitFile);
        if (kitFile != null) writeSection(yaml.getConfigurationSection("soup-kit"),
                new File(kitFile.getParentFile(), "kit-soup.yml"));
        writeSection(yaml.getConfigurationSection("supply"), supplyFile);
        if (supplyFile != null) writeSection(yaml.getConfigurationSection("soup-supply"),
                new File(supplyFile.getParentFile(), "supply-soup.yml"));
    }

    public boolean delete(String name) {
        return find(name).map(File::delete).orElse(false);
    }

    private static void writeSection(ConfigurationSection section, File target) throws IOException {
        if (section == null || target == null) {
            return;
        }
        YamlConfiguration out = new YamlConfiguration();
        copy(section, out);
        out.save(target);
    }

    /** 하위 항목까지 그대로 복사 */
    static void copy(ConfigurationSection src, ConfigurationSection dst) {
        for (String key : src.getKeys(false)) {
            if (src.isConfigurationSection(key)) {
                copy(src.getConfigurationSection(key), dst.createSection(key));
            } else {
                dst.set(key, src.get(key));
            }
        }
    }

    private File file(String name) {
        return new File(dir, fileName(name, nativeCharset()) + ".yml");
    }

    /** 파일 이름(확장자 제외). 파일 시스템 인코딩으로 쓸 수 없는 이름은 16진수로 바꿉니다. */
    static String fileName(String name, Charset charset) {
        if (charset.newEncoder().canEncode(name)) {
            return name;
        }
        return "preset_" + HexFormat.of().formatHex(name.getBytes(StandardCharsets.UTF_8));
    }

    private static Charset nativeCharset() {
        try {
            return Charset.forName(System.getProperty("sun.jnu.encoding", "UTF-8"));
        } catch (RuntimeException e) {
            return StandardCharsets.UTF_8;
        }
    }

    private static Optional<YamlConfiguration> read(File f) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(f);
            return Optional.of(yaml);
        } catch (IOException | InvalidConfigurationException e) {
            return Optional.empty();
        }
    }

    /** 프리셋 하나(파일 내용) */
    public record Preset(String name, YamlConfiguration yaml) {

        public boolean hasKit() {
            return yaml.isConfigurationSection("kit");
        }

        public boolean hasSupply() {
            return yaml.isConfigurationSection("supply");
        }

        public long savedAt() {
            return yaml.getLong("saved-at", 0);
        }

        public ConfigurationSection config() {
            ConfigurationSection c = yaml.getConfigurationSection("config");
            return c != null ? c : yaml.createSection("config");
        }
    }
}
