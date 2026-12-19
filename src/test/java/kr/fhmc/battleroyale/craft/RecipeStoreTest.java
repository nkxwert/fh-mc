package kr.fhmc.battleroyale.craft;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RecipeStoreTest {
    @TempDir Path dir;
    Path file;
    RecipeStore store;
    final List<String> grid = List.of("", "", "", "", "IRON_INGOT", "", "", "STICK", "STICK");

    @BeforeEach void setup() throws Exception {
        file = dir.resolve("recipes.yml");
        Files.writeString(file, "");
        store = new RecipeStore(file);
        store.change(0, yaml -> {
            var row = yaml.createSection("example");
            row.set("name", "시험");
            row.set("result", "ARROW");
            row.set("amount", 5);
            row.set("limit", 2);
            row.set("category", "전투");
            row.set("description", "설명");
            row.set("phase", "PREP");
            row.set("grid", grid);
            row.createSection("ingredients", Formula.counts(grid));
        }, entries -> assertEquals(1, entries.size()));
    }

    @Test void roundTrip() throws Exception {
        Formula saved = new RecipeStore(file).entries().getFirst();
        assertEquals("설명", saved.description());
        assertEquals("전투", saved.category());
        assertEquals(5, saved.amount());
        assertEquals(grid, saved.grid());
        assertEquals(2, saved.needs().get("STICK"));
        assertTrue(saved.available("PREP"));
        assertFalse(saved.available("KILL"));
    }

    @Test void shapeTrimsEmptyEdges() {
        assertArrayEquals(new String[]{"E ", "HI"}, Formula.pattern(grid));
        assertArrayEquals(new String[]{"A  ", "   ", "  I"},
                Formula.pattern(List.of("A","","","","","","","","A")));
    }

    @Test void toggleEditDelete() throws Exception {
        store.change(1, y -> y.set("example.enabled", false), a -> {});
        assertFalse(new RecipeStore(file).entries().getFirst().available("PREP"));
        store.change(2, y -> y.set("example.limit", 10), a -> {});
        assertEquals(10, store.entries().getFirst().limit());
        store.change(3, y -> y.set("example", null), a -> {});
        assertTrue(new RecipeStore(file).entries().isEmpty());
    }

    @Test void staleMenuRejected() throws Exception {
        assertThrows(IllegalStateException.class, () -> store.change(0, y -> y.set("example", null), a -> fail()));
        assertEquals(1, store.entries().size());
    }

    @Test void externalEditPreserved() throws Exception {
        Files.writeString(file, "# 변경");
        assertThrows(IllegalStateException.class, () -> store.change(1, y -> {}, a -> fail()));
        assertEquals("# 변경", Files.readString(file));
    }

    @Test void registrationFailureRestoresOldState() throws Exception {
        String before = Files.readString(file);
        List<Integer> applied = new ArrayList<>();
        assertThrows(IllegalArgumentException.class, () -> store.change(1, y -> y.set("example.limit", 3), a -> {
            int n = a.getFirst().limit();
            applied.add(n);
            if (n == 3) throw new IllegalArgumentException();
        }));
        assertEquals(List.of(3, 2), applied);
        assertEquals(before, Files.readString(file));
        assertEquals(1, store.revision());
    }

    @Test void invalidGridOrPhaseRejected() throws Exception {
        String before = Files.readString(file);
        assertThrows(IllegalArgumentException.class, () -> store.change(1,
                y -> y.set("example.grid", List.of("STONE")), a -> fail()));
        assertThrows(IllegalArgumentException.class, () -> store.change(1,
                y -> y.set("example.phase", "END"), a -> fail()));
        assertEquals(before, Files.readString(file));
    }

    @Test void oldFormatSurvivesChange() throws Exception {
        Files.copy(Path.of("src/main/resources/recipes.yml"), file, StandardCopyOption.REPLACE_EXISTING);
        var original = new RecipeStore(file);
        original.change(0, y -> y.set("coal.enabled", false), a -> {});
        var restored = new RecipeStore(file);
        assertEquals(18, restored.entries().size());
        assertEquals(17, restored.entries().stream().filter(Formula::enabled).count());
        assertEquals(6, restored.entries().stream().filter(f -> f.enchant() != null).count());
    }
}
