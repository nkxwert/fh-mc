package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

record Formula(String id, String name, int limit, String result, int amount,
               Map<String, Integer> needs, String enchant, int level, boolean enabled,
               String phase, String category, String description, List<String> grid, String output,
               List<Ability> abilities) {
    Formula(String id, String name, int limit, String result, int amount,
            Map<String, Integer> needs, String enchant, int level) {
        this(id, name, limit, result, amount, needs, enchant, level, true, "ALL", "일반", "", List.of(), "", List.of());
    }

    boolean available(String state) {
        return enabled && ("PREP".equals(state) || "KILL".equals(state))
                && (phase.equals("ALL") || phase.equals(state));
    }

    static Map<String, Integer> counts(List<String> grid) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String item : grid) if (!item.isEmpty()) counts.merge(item, 1, Integer::sum);
        return counts;
    }

    static String[] pattern(List<String> grid) {
        int left = 2, right = 0, top = 2, bottom = 0;
        for (int i = 0; i < 9; i++) if (!grid.get(i).isEmpty()) {
            left = Math.min(left, i % 3);
            right = Math.max(right, i % 3);
            top = Math.min(top, i / 3);
            bottom = Math.max(bottom, i / 3);
        }
        List<String> rows = new ArrayList<>();
        for (int y = top; y <= bottom; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = left; x <= right; x++) {
                int i = 3 * y + x;
                row.append(grid.get(i).isEmpty() ? ' ' : (char) ('A' + i));
            }
            rows.add(row.toString());
        }
        return rows.toArray(String[]::new);
    }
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
                    Collections.unmodifiableMap(needs), row.getString("enchant"), row.getInt("level", 1),
                    row.getBoolean("enabled", true), row.getString("phase", "ALL"),
                    row.getString("category", GuideIndex.category(id)), row.getString("description", ""),
                    List.copyOf(row.getStringList("grid")), row.getString("output", ""), Ability.read(row));
            if (!Set.of("ALL", "PREP", "KILL").contains(f.phase)
                    || (!f.grid.isEmpty() && (f.grid.size() != 9 || !counts(f.grid).equals(needs))))
                throw new IllegalArgumentException("배치 또는 시간대 오류: " + id);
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
