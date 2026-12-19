package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

record Formula(String id, String name, int limit, String result, int amount,
               Map<String, Integer> needs, String enchant, int level) {
    static List<Formula> read(ConfigurationSection root) {
        List<Formula> list = new ArrayList<>();
        Set<Map<String, Integer>> seen = new HashSet<>();
        for (String id : root.getKeys(false)) {
            ConfigurationSection row = root.getConfigurationSection(id);
            if (!id.matches("[a-z][a-z0-9_]*") || row == null)
                throw new IllegalArgumentException("잘못된 조합법 ID: " + id);
            Map<String, Integer> needs = new LinkedHashMap<>();
            ConfigurationSection items = row.getConfigurationSection("ingredients");
            if (items != null) for (String key : items.getKeys(false))
                needs.put(key, items.getInt(key));
            Formula f = new Formula(id, row.getString("name", ""), row.getInt("limit"),
                    row.getString("result", ""), row.getInt("amount", 1),
                    Collections.unmodifiableMap(needs), row.getString("enchant"), row.getInt("level", 1));
            if (needs.isEmpty() || needs.values().stream().anyMatch(n -> n < 1 || n > 9)
                    || needs.values().stream().mapToInt(n -> n).sum() > 9 || !seen.add(needs)
                    || f.limit < 1 || f.name.isBlank() || f.amount < 1 || f.result.isBlank()
                    || f.level < 1)
                throw new IllegalArgumentException("조합법 중복 또는 설정 오류: " + id);
            list.add(f);
        }
        return List.copyOf(list);
    }

    int missing(Map<String, Integer> stock) {
        return needs.entrySet().stream().mapToInt(e ->
                Math.max(0, e.getValue() - stock.getOrDefault(e.getKey(), 0))).sum();
    }
}
