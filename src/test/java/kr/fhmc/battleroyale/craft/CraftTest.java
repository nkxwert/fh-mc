package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CraftTest {
    private static final Formula TEST = new Formula("a", "시험", 1, "C", 4,
            Map.of("A", 3, "B", 1), null, 1);

    private static Pack.Slot slot(String name, int n) {
        return new Pack.Slot(name, n, name.equals("C"));
    }

    @Test void defaults() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/recipes.yml").toFile());
        List<Formula> list = Formula.read(yaml);
        assertEquals(18, list.size());
        for (Formula f : list) {
            List<Pack.Slot> items = f.needs().entrySet().stream()
                    .map(e -> slot(e.getKey(), e.getValue())).toList();
            assertEquals(0, f.missing(f.needs()));
            var made = Pack.plan(items, f, 64);
            assertNotNull(made);
            assertEquals(f.amount(), Arrays.stream(made).mapToInt(Pack.Slot::size).sum());
            assertEquals(f.result(), made[0].type());
        }
    }

    @Test void invalidAndDuplicate() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.load(Path.of("src/main/resources/recipes.yml").toFile());
        y.set("iron.ingredients", y.getConfigurationSection("coal.ingredients"));
        assertThrows(IllegalArgumentException.class, () -> Formula.read(y));
        y.set("iron.ingredients", Map.of("STONE", 10));
        assertThrows(IllegalArgumentException.class, () -> Formula.read(y));
    }

    @Test void splitAndMerge() {
        var items = List.of(slot("A", 2), slot("A", 4), slot("B", 2), slot("C", 63));
        assertArrayEquals(new Pack.Slot[]{slot("C", 3), slot("A", 3), slot("B", 1), slot("C", 64)},
                Pack.plan(items, TEST, 64));
    }

    @Test void noSpaceAndNoLoss() {
        var items = List.of(slot("A", 4), slot("B", 2), slot("C", 62));
        assertNull(Pack.plan(items, TEST, 64));
        assertEquals(4, items.getFirst().size());
    }

    @Test void fullInventoryUsesSmallStackRegardlessOfOrder() {
        var items = new java.util.ArrayList<>(List.of(slot("A", 64), slot("B", 64), slot("A", 3)));
        for (int i = 0; i < 3; i++) {
            java.util.Collections.rotate(items, 1);
            var after = Arrays.asList(Pack.plan(items, TEST, 64));
            assertTrue(after.contains(slot("C", 4)));
            assertTrue(after.contains(slot("A", 64)));
            assertTrue(after.contains(slot("B", 63)));
        }
    }

    @Test void previousServerLinksExpire() {
        assertNotEquals(new RoundLedger().token(TEST), new RoundLedger().token(TEST));
    }

    @Test void allOnlyIncludesPlayablePhases() {
        assertFalse(TEST.available("LOBBY"));
        assertFalse(TEST.available("END"));
        assertTrue(TEST.available("PREP"));
        assertTrue(TEST.available("KILL"));
    }

    @Test void missingAndDoubleClick() {
        assertEquals(2, TEST.missing(Map.of("A", 1, "B", 7)));
        var made = Pack.plan(List.of(slot("A", 3), slot("B", 1)), TEST, 64);
        assertNull(Pack.plan(Arrays.asList(made), TEST, 64));
    }

    @Test void perPlayerAndRound() {
        RoundLedger ledger = new RoundLedger();
        UUID id = UUID.randomUUID();
        String old = ledger.token(TEST);
        assertTrue(ledger.use(id, TEST));
        assertFalse(ledger.use(UUID.fromString(id.toString()), TEST));
        assertFalse(ledger.suggest(id, TEST, true, 501));
        assertTrue(ledger.use(UUID.randomUUID(), TEST));
        ledger.reset();
        assertNotEquals(old, ledger.token(TEST));
        assertTrue(ledger.use(id, TEST));
    }

    @Test void lastIngredientBypassesIncompleteHint() {
        var ledger = new RoundLedger();
        UUID id = UUID.randomUUID();
        assertTrue(ledger.suggest(id, TEST, false, 1));
        assertTrue(ledger.suggest(id, TEST, true, 2));
        assertFalse(ledger.suggest(id, TEST, true, 3));
    }

    @Test void hintThrottle() {
        var ledger = new RoundLedger();
        UUID id = UUID.randomUUID();
        assertTrue(ledger.suggest(id, TEST, true, 1));
        assertFalse(ledger.suggest(id, TEST, true, 200));
        assertTrue(ledger.suggest(id, TEST, true, 201));
    }
}
