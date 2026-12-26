package kr.fhmc.battleroyale.game;

import java.util.*;

public final class KillRanking {
    private final boolean teams;
    private final Map<Object,Integer> scores=new LinkedHashMap<>();
    private final Map<Object,List<UUID>> members=new HashMap<>();
    private final Map<Object,String> names=new HashMap<>();
    private final List<Object> order;
    private final Map<Object,Integer> places=new HashMap<>();

    public KillRanking(Collection<Participant> players,boolean teams) {
        this.teams=teams;
        for(Participant p:players) {
            Object key=key(p);
            scores.merge(key,p.kills(),Integer::sum);
            members.computeIfAbsent(key,k->new ArrayList<>()).add(p.id());
            names.put(key,teams?(p.team()+1)+"팀":p.name());
        }
        order=new ArrayList<>(scores.keySet());
        order.sort(Comparator.<Object>comparingInt(scores::get).reversed().thenComparing(names::get));
        int rank=0,previous=-1;
        for(int i=0;i<order.size();i++) {
            Object key=order.get(i);
            if(scores.get(key)!=previous) rank=i+1;
            previous=scores.get(key);
            places.put(key,rank);
        }
    }

    private Object key(Participant p) { return teams?p.team():p.id(); }
    public int place(Participant p) { return places.get(key(p)); }
    public List<String> top(int limit) {
        return order.stream().limit(limit).map(k->places.get(k)+"위  "+names.get(k)+"  "+scores.get(k)+"킬").toList();
    }
    public WinResult result() {
        if(order.isEmpty() || scores.get(order.getFirst())==0) return WinResult.draw("처치 없음");
        if(order.size()>1 && places.get(order.get(1))==1) return WinResult.draw("최다 킬 동점");
        Object first=order.getFirst();
        return new WinResult(members.get(first),"최다 킬",teams?(Integer)first:-1);
    }
}
