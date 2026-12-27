package kr.fhmc.battleroyale.preset;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PresetStoreTest {

    @TempDir
    File dir;

    YamlConfiguration config() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("lobby.min-players", 3);
        c.set("game.prep-seconds", 900);
        c.set("map.size", 1000);
        c.set("border.phases", List.of(Map.of("wait", 60, "target", 600, "shrink", 300)));
        c.set("teams.mode", "team");
        c.set("teams.colors", List.of("red", "blue"));
        c.set("rules.modifiers", List.of("speed"));
        c.set("rules.attack-speed", 16.0);
        c.set("stats.kd-min-games", 5);
        return c;
    }

    @Test
    void saveAndApplyRoundTrip() throws Exception {
        File kit = new File(dir, "kit.yml");
        File supply = new File(dir, "supply.yml");
        YamlConfiguration k = new YamlConfiguration();
        k.set("level", 30);
        k.set("items.0", "AAAA");
        k.save(kit);
        YamlConfiguration sp = new YamlConfiguration();
        sp.set("picks", 4);
        sp.save(supply);

        PresetStore store = new PresetStore(new File(dir, "presets"));
        YamlConfiguration c = config();
        File soup = new File(dir, "kit-soup.yml");
        k.set("level", 7);
        k.save(soup);
        store.save("테스트 1", c, kit, supply, 123L);
        assertTrue(store.exists("테스트 1"));

        // 설정을 바꾼 뒤 불러오면 원래대로
        c.set("game.prep-seconds", 60);
        c.set("map.size", 300);
        c.set("teams.mode", "solo");
        c.set("rules.modifiers", List.of());
        c.set("lobby.min-players", 9);
        c.set("stats.kd-min-games", 1);
        c.set("map.extra", "남으면 안 됨");
        k.set("level", 0);
        k.save(kit);
        new YamlConfiguration().save(supply);
        new YamlConfiguration().save(soup);

        PresetStore.Preset preset = store.get("테스트 1").orElseThrow();
        assertTrue(preset.hasKit());
        assertEquals(123L, preset.savedAt());
        store.apply(preset, c, kit, supply);

        assertEquals(900, c.getInt("game.prep-seconds"));
        assertEquals(1000, c.getInt("map.size"));
        assertNull(c.get("map.extra"), "항목 전체를 교체");
        assertEquals("team", c.getString("teams.mode"));
        assertEquals(List.of("red", "blue"), c.getStringList("teams.colors"));
        assertEquals(List.of("speed"), c.getStringList("rules.modifiers"));
        assertEquals(16.0, c.getDouble("rules.attack-speed"));
        assertEquals(1, c.getMapList("border.phases").size());
        assertEquals(600, ((Number) c.getMapList("border.phases").get(0).get("target")).intValue());
        assertEquals(9, c.getInt("lobby.min-players"), "로비 설정은 프리셋에 없음");
        assertEquals(1, c.getInt("stats.kd-min-games"), "전적 설정은 프리셋에 없음");
        assertEquals(7, YamlConfiguration.loadConfiguration(soup).getInt("level"));
        assertEquals(30, YamlConfiguration.loadConfiguration(kit).getInt("level"));
        assertEquals("AAAA", YamlConfiguration.loadConfiguration(kit).getString("items.0"));
        assertEquals(4, YamlConfiguration.loadConfiguration(supply).getInt("picks"));
    }

    @Test
    void presetWithoutKitKeepsCurrentKit() throws Exception {
        File kit = new File(dir, "kit.yml");
        YamlConfiguration k = new YamlConfiguration();
        k.set("level", 7);
        k.save(kit);
        PresetStore store = new PresetStore(new File(dir, "presets"));
        store.save("규칙만", config(), null, null, 1L);
        PresetStore.Preset preset = store.get("규칙만").orElseThrow();
        assertFalse(preset.hasKit());
        store.apply(preset, config(), kit, null);
        assertEquals(7, YamlConfiguration.loadConfiguration(kit).getInt("level"));
    }

    @Test
    void listAndDelete() throws Exception {
        PresetStore store = new PresetStore(new File(dir, "presets"));
        assertTrue(store.list().isEmpty(), "폴더가 없어도 빈 목록");
        store.save("b", config(), null, null, 1L);
        store.save("A", config(), null, null, 1L);
        assertEquals(List.of("A", "b"), store.list().stream().map(PresetStore.Preset::name).toList());
        assertTrue(store.delete("A"));
        assertFalse(store.delete("A"));
        assertEquals(1, store.list().size());
        assertTrue(store.get("없음").isEmpty());
    }

    @Test
    void names() {
        assertEquals("빠른 판", PresetNames.normalize("  빠른   판 "));
        assertEquals("UHC_2-v", PresetNames.normalize("UHC_2-v"));
        assertThrows(IllegalArgumentException.class, () -> PresetNames.normalize(" "));
        assertThrows(IllegalArgumentException.class, () -> PresetNames.normalize("../config"));
        assertThrows(IllegalArgumentException.class, () -> PresetNames.normalize("a/b"));
        assertThrows(IllegalArgumentException.class, () -> PresetNames.normalize("가".repeat(25)));
    }

    @Test
    void 한글을_못_쓰는_파일시스템에서는_16진수_파일이름() {
        assertEquals("표준", PresetStore.fileName("표준", java.nio.charset.StandardCharsets.UTF_8));
        String hex = PresetStore.fileName("빠른 판", java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(hex.matches("preset_[0-9a-f]+"), hex);
        assertEquals("UHC", PresetStore.fileName("UHC", java.nio.charset.StandardCharsets.US_ASCII));
    }

    @Test
    void 파일_안의_이름을_목록에_표시() throws Exception {
        PresetStore store = new PresetStore(dir);
        store.save("한글 이름", config(), null, null, 1L);
        assertEquals(List.of("한글 이름"), store.list().stream().map(PresetStore.Preset::name).toList());
        assertTrue(store.get("한글 이름").isPresent());
    }
}
