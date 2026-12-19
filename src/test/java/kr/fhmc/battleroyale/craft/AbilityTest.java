package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static kr.fhmc.battleroyale.craft.Ability.Trigger.*;
import static kr.fhmc.battleroyale.craft.Ability.Effect.*;
import static org.junit.jupiter.api.Assertions.*;

class AbilityTest {
    private final AbilityClock clock = new AbilityClock();
    private final AbilityClock.Key key = new AbilityClock.Key(UUID.randomUUID(), "blade", 0);
    private final Ability drain = new Ability(ATTACK, DRAIN, 20, 2, 5, 5);
    private final Ability use = new Ability(USE, DASH, 100, 3, 5, 0);

    @Test void chanceBoundary() {
        assertFalse(clock.activate(key, drain, 20));
        assertEquals(0, clock.seconds(key));
        assertTrue(clock.activate(key, drain, 19));
        assertFalse(clock.activate(key, drain, 0));
    }

    @Test void exactExpiry() {
        assertTrue(clock.activate(key, drain, 0));
        assertEquals(5, clock.seconds(key));
        for (int t = 0; t < 99; t++) clock.tick();
        assertEquals(1, clock.seconds(key));
        assertFalse(clock.activate(key, drain, 1));
        clock.tick();
        assertTrue(clock.activate(key, drain, 1));
    }

    @Test void independentCooldowns() {
        assertTrue(clock.activate(key, drain, 0));
        assertTrue(clock.activate(new AbilityClock.Key(key.owner(), "blade", 1), drain, 0));
        assertTrue(clock.activate(new AbilityClock.Key(key.owner(), "bow", 0), drain, 0));
        assertTrue(clock.activate(new AbilityClock.Key(UUID.randomUUID(), "blade", 0), drain, 0));
        assertFalse(clock.activate(new AbilityClock.Key(UUID.fromString(key.owner().toString()), "blade", 0), drain, 0));
        clock.reset();
        assertTrue(clock.activate(key, drain, 0));
    }

    @Test void zeroCooldown() {
        for (int i = 0; i < 100; i++) assertTrue(clock.activate(key, use, i));
    }

    @Test void pvpRestrictions() {
        assertFalse(Ability.pvpAllowed(false, false, false, true));
        assertFalse(Ability.pvpAllowed(true, true, false, true));
        assertFalse(Ability.pvpAllowed(true, false, true, false));
        assertTrue(Ability.pvpAllowed(true, false, true, true));
        assertTrue(Ability.pvpAllowed(true, false, false, false));
    }

    @Test void drainCap() {
        assertEquals(0, drain.bounded(0, 10));
        assertEquals(0.5, drain.bounded(0.5, 10));
        assertEquals(1, drain.bounded(20, 1));
        assertEquals(2, drain.bounded(10, 10));
    }

    @Test void invalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new Ability(WEAR, POISON, 100, 1, 5, 10));
        assertThrows(IllegalArgumentException.class, () -> new Ability(USE, HEAL, 101, 1, 5, 10));
        assertThrows(IllegalArgumentException.class, () -> new Ability(USE, HEAL, 0, 1, 5, 10));
        assertThrows(IllegalArgumentException.class, () -> new Ability(USE, DASH, 100, 6, 5, 10));
        assertThrows(IllegalArgumentException.class, () -> new Ability(WEAR, SPEED, 100, 1, 301, 10));
        assertThrows(IllegalArgumentException.class, () -> new Ability(HURT, REDUCE, 100, 1, 5, -1));
    }

    @Test void compatibleTriggers() {
        for (var t : Ability.Trigger.values()) {
            assertEquals(t == ATTACK || t == SHOT, DAMAGE.supports(t));
            assertEquals(t == HURT, REFLECT.supports(t));
            assertEquals(t == MINE, EXTRA.supports(t));
            assertEquals(t == USE, DASH.supports(t));
            assertTrue(HEAL.supports(t));
        }
    }

    @Test void fullRoundTrip() throws Exception {
        for (var effect : Ability.Effect.values()) for (var trigger : Ability.Trigger.values()) {
            if (!effect.supports(trigger)) continue;
            var a = new Ability(trigger, effect, 50, effect.max, 300, 3600);
            var yaml = new YamlConfiguration();
            Ability.write(yaml, List.of(a));
            var loaded = new YamlConfiguration();
            loaded.loadFromString(yaml.saveToString());
            assertEquals(List.of(a), Ability.read(loaded));
            assertTrue(a.summary().contains(effect.label));
        }
    }

    @Test void persistEditRemove(@TempDir Path dir) throws Exception {
        Path path = Files.copy(Path.of("src/main/resources/recipes.yml"), dir.resolve("recipes.yml"));
        var store = new RecipeStore(path);
        assertTrue(store.entries().stream().allMatch(f -> f.abilities().isEmpty()));
        var rules = List.of(drain, use, new Ability(KILL, HEAL, 100, 2, 1, 3), new Ability(HURT, REFLECT, 25, 2, 1, 5));
        store.change(0, y -> Ability.write(y.getConfigurationSection("blade"), rules), items -> {});
        var next = new RecipeStore(path);
        assertEquals(rules, next.entries().stream().filter(f -> f.id().equals("blade")).findFirst().orElseThrow().abilities());
        String saved = Files.readString(path);
        assertThrows(IllegalArgumentException.class, () -> next.change(0,
                y -> y.set("blade.abilities.slot1.chance", "오류"), a -> fail()));
        assertEquals(saved, Files.readString(path));
        next.change(0, y -> Ability.write(y.getConfigurationSection("blade"), List.of()), items -> {});
        assertTrue(new RecipeStore(path).entries().stream().allMatch(f -> f.abilities().isEmpty()));
    }

    @Test void rejectExcessSlots() {
        var y = new YamlConfiguration();
        Ability.write(y, Collections.nCopies(5, drain));
        assertThrows(IllegalArgumentException.class, () -> Ability.read(y));
    }
}
