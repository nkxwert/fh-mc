package kr.fhmc.battleroyale.craft;

import org.bukkit.Material;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SpecialRecipesTest {
    @TempDir Path dir;
    Path file;
    String defaults;
    RecipeStore store;

    @BeforeEach void setup() throws Exception {
        Path resources = Path.of("src/main/resources");
        file = Files.copy(resources.resolve("recipes.yml"), dir.resolve("recipes.yml"));
        defaults = Files.readString(resources.resolve("special-recipes.yml"));
        store = new RecipeStore(file);
    }

    private List<Formula> specials() throws Exception {
        store.addSpecials(defaults, true, entries -> assertEquals(27, entries.size()));
        return GuideIndex.filter(store.entries(), "", false, true, f -> true);
    }

    @Test void freshInstallAndReload() throws Exception {
        var list = specials();
        assertEquals(9, list.size());
        assertEquals(0, GuideIndex.lastPage(store.entries().size()));
        assertEquals(store.entries(), new RecipeStore(file).entries());
        assertFalse(Files.exists(dir.resolve("recipes-before-v0.5.yml.bak")));
        assertEquals(EnumSet.allOf(Ability.Trigger.class), list.stream()
                .flatMap(f -> f.abilities().stream()).map(Ability::trigger).collect(Collectors.toSet()));
    }

    @Test void craftEveryItemOnce() throws Exception {
        var ledger = new RoundLedger();
        UUID player = UUID.randomUUID();
        for (Formula f : specials()) {
            assertEquals(1, f.limit());
            assertEquals(1, f.amount());
            assertNotNull(Material.valueOf(f.result()));
            List<Pack.Slot> items = new ArrayList<>();
            f.needs().forEach((name, count) -> {
                assertNotNull(Material.valueOf(name));
                items.add(new Pack.Slot(name, count, false));
            });
            var after = Pack.plan(items, f, 1);
            assertNotNull(after, f.id());
            assertEquals(f.result(), after[0].type());
            assertEquals(1, Arrays.stream(after).mapToInt(Pack.Slot::size).sum());
            assertNull(Pack.plan(items.subList(1, items.size()), f, 1));
            assertTrue(ledger.use(player, f));
            assertFalse(ledger.use(player, f));
            assertTrue(ledger.use(UUID.randomUUID(), f));
        }
    }

    @Test void combinedGuideFilters() throws Exception {
        specials();
        var weapons = GuideIndex.filter(store.entries(), "무기", true, true,
                f -> f.id().equals("blood_edge") || f.id().equals("blade"));
        assertEquals(List.of("blood_edge"), weapons.stream().map(Formula::id).toList());
        assertEquals(8, GuideIndex.filter(store.entries(), "", true, true, f -> f.available("KILL")).size());
        assertEquals(9, GuideIndex.filter(store.entries(), "", true, true, f -> f.available("PREP")).size());
    }

    @Test void oldSettingsAndBackup() throws Exception {
        store.change(0, y -> {
            y.set("pick.enabled", false);
            y.set("blade.limit", 3);
            y.set("coal", null);
        }, a -> {});
        String old = Files.readString(file);
        var existing = store.entries();
        assertTrue(store.addSpecials(defaults, false, a -> {}).isEmpty());
        assertEquals(old, Files.readString(dir.resolve("recipes-before-v0.5.yml.bak")));
        assertEquals(26, store.entries().size());
        assertEquals(existing, store.entries().subList(0, existing.size()));
    }

    @Test void idAndMaterialConflicts() throws Exception {
        store.change(0, y -> {
            y.set("blood_edge", y.getConfigurationSection("blade"));
            y.set("blade", null);
            y.createSection("bow.ingredients", Map.of("STICK", 3, "STRING", 3, "LAPIS_LAZULI", 2, "GOLD_INGOT", 1));
        }, a -> {});
        var skipped = store.addSpecials(defaults, false, a -> {});
        assertEquals(List.of("blood_edge", "frost_string"), skipped);
        var restored = new RecipeStore(file).entries();
        assertEquals(25, restored.size());
        assertEquals("자철석 칼날", restored.stream().filter(f -> f.id().equals("blood_edge")).findFirst().orElseThrow().name());
        assertTrue(restored.stream().noneMatch(f -> f.id().equals("frost_string")));
    }

    @Test void removedItemsStayRemoved() throws Exception {
        specials();
        store.change(store.revision(), y -> y.set("forge_pick", null), a -> {});
        var restart = new RecipeStore(file);
        restart.addSpecials(defaults, false, a -> assertEquals(26, a.size()));
        assertTrue(restart.entries().stream().noneMatch(f -> f.id().equals("forge_pick")));
    }

    @Test void failedRegistrationRetries() throws Exception {
        String original = Files.readString(file);
        var applied = new ArrayList<Integer>();
        assertThrows(IllegalArgumentException.class, () -> store.addSpecials(defaults, false, list -> {
            applied.add(list.size());
            if (list.size() == 27) throw new IllegalArgumentException();
        }));
        assertEquals(List.of(27, 18), applied);
        assertEquals(original, Files.readString(file));
        assertFalse(Files.exists(dir.resolve("recipes-v0.5.applied")));
        store.addSpecials(defaults, false, a -> assertEquals(27, a.size()));
        assertEquals(original, Files.readString(dir.resolve("recipes-before-v0.5.yml.bak")));
    }

    @Test void maximumProcsInOneMinute() throws Exception {
        // 매 틱 조건이 맞고 확률도 항상 통과하는 경우의 상한입니다.
        Map<String,Integer> limits = Map.of("blood_edge", 10, "frost_string", 8, "victor_axe", 3,
                "wind_quill", 4, "clear_charm", 2, "guard_plate", 8, "escape_steps", 4);
        Map<String,Integer> actual = new HashMap<>();
        for (Formula f : specials()) {
            if (!limits.containsKey(f.id())) continue;
            var clock = new AbilityClock();
            var key = new AbilityClock.Key(UUID.randomUUID(), f.id(), 0);
            for (int tick = 0; tick < 1200; tick++) {
                if (clock.activate(key, f.abilities().getFirst(), 0)) actual.merge(f.id(), 1, Integer::sum);
                clock.tick();
            }
        }
        assertEquals(limits, actual);
    }

    @Test void recoveryAndMovementCeilings() throws Exception {
        for (Formula f : specials()) for (Ability a : f.abilities()) {
            if (a.effect() == Ability.Effect.HEAL) assertEquals(Ability.Trigger.KILL, a.trigger());
            if (a.effect() == Ability.Effect.DRAIN) {
                assertTrue(a.chance() <= 25 && a.cooldown() >= 6 && a.power() <= 2);
                assertEquals(1.5, a.bounded(1.5, 10));
            }
            if (a.trigger() == Ability.Trigger.USE) assertTrue(a.cooldown() >= 15);
            if (a.effect() == Ability.Effect.SLOWNESS || a.effect() == Ability.Effect.SPEED)
                assertTrue(a.duration() <= 3 && a.cooldown() >= 8 && a.power() == 1);
        }
    }
}
