package kr.fhmc.battleroyale.craft;

import java.util.*;
import java.util.function.Predicate;

final class GuideIndex {
    static final int PAGE = 27;

    static String category(String id) {
        return switch (id) {
            case "coal", "iron", "gold", "thread", "hide" -> "재료";
            case "blade", "bow", "arrows" -> "무기";
            case "boots", "chest" -> "방어구";
            case "pick", "axe" -> "도구";
            case "food", "apple", "carrot" -> "회복";
            case "books", "xp", "pearl" -> "특수";
            default -> "일반";
        };
    }

    static List<Formula> filter(Collection<Formula> all, String category, boolean readyOnly,
                                Predicate<Formula> ready) {
        return filter(all, category, readyOnly, false, ready);
    }

    static List<Formula> filter(Collection<Formula> all, String category, boolean readyOnly,
                                boolean abilityOnly, Predicate<Formula> ready) {
        return all.stream().filter(Formula::enabled)
                .filter(f -> !abilityOnly || !f.abilities().isEmpty())
                .filter(f -> category.isEmpty() || category.equals(f.category()))
                .filter(f -> !readyOnly || ready.test(f)).toList();
    }

    static int lastPage(int count) { return Math.max(0, (count - 1) / PAGE); }

    static List<String> layout(Formula f) {
        if (!f.grid().isEmpty()) return f.grid();
        List<String> cells = new ArrayList<>();
        f.needs().forEach((type, n) -> cells.addAll(Collections.nCopies(n, type)));
        while (cells.size() < 9) cells.add("");
        return cells;
    }
}
