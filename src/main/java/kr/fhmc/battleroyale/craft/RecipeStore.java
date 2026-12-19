package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** 서버 스레드에서 검증, 등록, 파일 교체를 순서대로 실행합니다. */
final class RecipeStore {
    private final Path path;
    private String source;
    private List<Formula> entries;
    private int revision;

    RecipeStore(Path path) throws Exception {
        this.path = path;
        source = Files.readString(path);
        entries = Formula.read(copy());
    }

    private YamlConfiguration copy() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(source);
        return yaml;
    }

    int revision() { return revision; }
    List<Formula> entries() { return entries; }

    /** 관리자 설정이 우선입니다. 한 번 적용한 뒤에는 삭제된 항목도 복원하지 않습니다. */
    List<String> addSpecials(String defaults, boolean fresh, Consumer<List<Formula>> apply) throws Exception {
        Path marker = path.resolveSibling("recipes-v0.5.applied");
        if (!fresh && Files.exists(marker)) {
            apply.accept(entries);
            return List.of();
        }
        var yaml = new YamlConfiguration();
        yaml.loadFromString(defaults);
        var bundled = Formula.read(yaml);
        List<String> skipped = new ArrayList<>();
        List<String> additions = new ArrayList<>();
        for (Formula f : bundled) {
            if (entries.stream().anyMatch(old -> old.id().equals(f.id()) || old.needs().equals(f.needs())))
                skipped.add(f.id());
            else additions.add(f.id());
        }
        if (additions.isEmpty()) {
            apply.accept(entries);
        } else {
            if (!fresh) {
                Path backup = path.resolveSibling("recipes-before-v0.5.yml.bak");
                if (!Files.exists(backup)) Files.copy(path, backup);
            }
            change(revision, next -> {
                for (String id : additions) next.set(id, yaml.getConfigurationSection(id));
            }, apply);
        }
        Files.writeString(marker, "0.5.0\n");
        return List.copyOf(skipped);
    }

    void change(int expected, Consumer<YamlConfiguration> edit, Consumer<List<Formula>> apply) throws Exception {
        if (revision != expected || !Files.readString(path).equals(source))
            throw new IllegalStateException("다른 변경이 있습니다. 메뉴를 다시 열거나 외부 변경 시 서버를 재시작하세요.");
        YamlConfiguration next = copy();
        edit.accept(next);
        List<Formula> proposed = Formula.read(next);
        String content = next.saveToString();
        Path temp = Files.createTempFile(path.getParent(), "recipes-", ".tmp");
        try {
            Files.writeString(temp, content);
            try {
                apply.accept(proposed);
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception error) {
                apply.accept(entries);
                throw error;
            }
            entries = proposed;
            source = content;
            revision++;
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
