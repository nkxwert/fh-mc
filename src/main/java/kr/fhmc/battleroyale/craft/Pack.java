package kr.fhmc.battleroyale.craft;

import java.util.*;

/** 실제 인벤토리를 바꾸기 전에 재료 차감과 결과물 수납을 모두 계산합니다. */
final class Pack {
    record Slot(String type, int size, boolean stackable) {}

    static Slot[] plan(List<Slot> slots, Formula f, int max) {
        Slot[] after = slots.toArray(Slot[]::new);
        Map<String, Integer> need = new HashMap<>(f.needs());
        // 작은 묶음부터 비워야 가방이 꽉 찼을 때도 결과물을 넣을 수 있습니다.
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++)
            if (need.containsKey(slots.get(i).type)) candidates.add(i);
        candidates.sort(Comparator.comparingInt(i -> slots.get(i).size));
        for (int i : candidates) {
            Slot slot = slots.get(i);
            int count = Math.min(slot.size, need.getOrDefault(slot.type, 0));
            if (count > 0) {
                after[i] = new Slot(slot.type, slot.size - count, slot.stackable);
                need.merge(slot.type, -count, Integer::sum);
            }
        }
        if (need.values().stream().anyMatch(n -> n != 0)) return null;
        int remaining = f.amount();
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < slots.size() && remaining > 0; i++) {
                Slot slot = slots.get(i);
                int size = after[i].size;
                if (empty ? size != 0 : size == 0 || !slot.stackable) continue;
                int add = Math.min(remaining, Math.max(0, max - size));
                after[i] = new Slot(f.result(), size + add, true);
                remaining -= add;
            }
        }
        return remaining == 0 ? after : null;
    }
}
