package kr.fhmc.battleroyale.game;

import java.util.*;

/** 경기 스레드 전용. 개인전에서는 팀 집계용 자료구조를 만들지 않는다. */
public final class KillRanking {
    private static final class Row {
        final Participant first;
        final String name;
        final List<UUID> members;
        int kills;
        int place;
        String line;

        Row(Participant p, boolean teams) {
            first = p;
            name = teams ? (p.team() + 1) + "팀" : p.name();
            members = teams ? new ArrayList<>() : List.of(p.id());
            kills = teams ? 0 : p.kills();
        }

        String line() {
            if (line == null) line = place + "위  " + name + "  " + kills + "킬";
            return line;
        }
    }

    static final class Cache {
        private KillRanking current;

        void clear() { current = null; }

        void recordKill(Participant player) {
            player.addKill();
            clear();
        }

        KillRanking get(Collection<Participant> players, boolean teams) {
            if (current == null || current.teams != teams) current = new KillRanking(players, teams);
            return current;
        }
    }

    private final boolean teams;
    private final List<Row> order;
    private final Map<Object,Row> rows;
    private List<String> leaders;

    public KillRanking(Collection<Participant> players, boolean teams) {
        this.teams = teams;
        order = new ArrayList<>(players.size());
        rows = HashMap.newHashMap(players.size());
        for (Participant p : players) {
            Object key = key(p);
            Row row = rows.get(key);
            if (row == null) {
                row = new Row(p, teams);
                rows.put(key, row);
                order.add(row);
            }
            if (teams) {
                row.kills += p.kills();
                row.members.add(p.id());
            }
        }
        order.sort(Comparator.<Row>comparingInt(r -> r.kills).reversed().thenComparing(r -> r.name));
        int rank = 0, previous = -1;
        for (int i = 0; i < order.size(); i++) {
            Row row = order.get(i);
            if (row.kills != previous) rank = i + 1;
            previous = row.kills;
            row.place = rank;
        }
    }

    private Object key(Participant p) { return teams ? p.team() : p.id(); }
    public int place(Participant p) { return rows.get(key(p)).place; }

    public List<String> top(int limit) {
        if (limit == 5 && leaders != null) return leaders;
        List<String> lines = order.stream().limit(limit).map(Row::line).toList();
        if (limit == 5) leaders = lines;
        return lines;
    }

    public WinResult result() {
        if (order.isEmpty() || order.getFirst().kills == 0) return WinResult.draw("처치 없음");
        if (order.size() > 1 && order.get(1).place == 1) return WinResult.draw("최다 킬 동점");
        Row first = order.getFirst();
        return new WinResult(first.members, "최다 킬", teams ? first.first.team() : -1);
    }
}
