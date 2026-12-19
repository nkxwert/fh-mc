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
