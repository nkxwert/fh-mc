package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.*;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GuideIndexTest {
    private YamlConfiguration yaml;
    private List<Formula> entries;

    @BeforeEach void load() throws Exception {
        yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/recipes.yml").toFile());
        entries = Formula.read(yaml);
    }

    @Test void defaultGroups() {
        assertEquals(Set.of("무기","방어구","재료","도구","회복","특수"),
                new HashSet<>(entries.stream().map(Formula::category).toList()));
        assertEquals(18, GuideIndex.filter(entries, "", false, f -> false).size());
    }

    @Test void customAndDisabled() {
        yaml.set("iron.category", "초반 추천");
        yaml.set("coal.enabled", false);
        var changed = Formula.read(yaml);
        assertEquals(17, GuideIndex.filter(changed, "", false, f -> true).size());
        assertEquals("iron", GuideIndex.filter(changed, "초반 추천", true, f -> true).getFirst().id());
    }

    @Test void combinedFilters() {
        var matches = GuideIndex.filter(entries, "무기", true, f -> Set.of("bow","apple").contains(f.id()));
        assertEquals(List.of("bow"), matches.stream().map(Formula::id).toList());
        assertTrue(GuideIndex.filter(entries, "무기", true, f -> false).isEmpty());
    }

    @Test void freeGridCounts() {
        for (Formula f : entries) {
            List<String> cells = GuideIndex.layout(f);
            assertEquals(9, cells.size());
            assertEquals(f.needs(), Formula.counts(cells));
        }
    }

    @Test void shapedGridKeepsHoles() {
        List<String> cells = List.of("STICK","","STICK","","COBBLESTONE","","STICK","COBBLESTONE","");
        yaml.set("coal.grid", cells);
        assertEquals(cells, GuideIndex.layout(Formula.read(yaml).getFirst()));
    }

    @Test void pageAfterCraft() {
        assertEquals(0, GuideIndex.lastPage(0));
        assertEquals(0, GuideIndex.lastPage(27));
        assertEquals(1, GuideIndex.lastPage(28));
        assertEquals(1, GuideIndex.lastPage(54));
        assertEquals(2, GuideIndex.lastPage(55));
    }
}
