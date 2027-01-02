package kr.fhmc.battleroyale.config;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

public record ModeRules(boolean soup, Set<Flag> flags, int duration, int delay, double heal,
                        int chests, int refill, int startSoups, int reward) {
    public enum Flag {
        INSTANT("수프 즉시 회복"), MIX("수프 추가 조합법"), CUSTOM("FH 커스텀 조합법",true,false),
        RAPID("공격 쿨타임 제거"), NO_CRAWL("지상 엎드리기 금지"), NO_HUNGER("허기 감소 방지"),
        RESPAWN("무한 부활"), CHESTS("파밍 상자"), DISCARD("빈 그릇 삭제",false,false),
        PREP("광물 시간",true,false), BORDER("자기장 축소",true,false),
        NO_REGEN("수프 모드 자연 회복 차단"), POOL("보급 후보에서 추가 추첨",false,false),
        VANILLA("기본 버섯 수프 조합법",true,true), CACTUS("선인장"), COCOA("코코아 콩"),
        POPPY("양귀비"), DANDELION("민들레"), BOTH("양귀비 + 민들레"), SWORD("검이 없을 때 철검 지급"),
        KEEP_INVENTORY("인벤세이브"), INSTANT_RESPAWN("즉시 리스폰"),
        RECIPE_CHAT("조합법 채팅 추천", true, true), RECIPE_TOAST("새 조합법 팝업", true, true),
        RECIPE_BOOK("조합법 도감 자동 지급", true, true),
        NO_OFFHAND("왼손 사용 금지"), WEAK_AXES("도끼 공격력 감소"), UNLIMITED_DURABILITY("내구도 무제한"),
        ARENA("버섯 아레나", false, false), BLOCK_HIT("블럭힛"), ALLOW_DRAW("무승부 허용",true,true);
        public final String label;
        final boolean br, soup;
        Flag(String label) { this(label,false,true); }
        Flag(String label, boolean br, boolean soup) { this.label=label; this.br=br; this.soup=soup; }
        public String key() { return name().toLowerCase(Locale.ROOT); }
    }
    public boolean arena() { return soup && on(Flag.ARENA); }
    public int mapSize(int configured) { return arena() ? 96 : configured; }
    public boolean instantRespawn() { return soup && on(Flag.RESPAWN) && on(Flag.INSTANT_RESPAWN); }
    public int respawnDelay() { return instantRespawn() ? 0 : delay; }
    public boolean keepInventory() { return soup && on(Flag.KEEP_INVENTORY); }
    public boolean survival() { return !flags.contains(Flag.ALLOW_DRAW); }
    public boolean killRace() { return soup && !survival(); }
    public boolean on(Flag f) {
        if (survival()) {
            if (f == Flag.BORDER) return true;
            if (f == Flag.RESPAWN || f == Flag.INSTANT_RESPAWN) return false;
        }
        return flags.contains(f);
    }
    public static String prefix(boolean soup) { return soup ? "rules.soup." : "rules.battle."; }
    public static ModeRules read(ConfigurationSection c) {
        boolean soup=c.getBoolean("game.soup",false);
        String k=prefix(soup);
        var flags=EnumSet.noneOf(Flag.class);
        for(Flag f:Flag.values()) if(c.getBoolean(k+f.key(),soup?f.soup:f.br)) flags.add(f);
        return new ModeRules(soup,Set.copyOf(flags),Math.clamp(c.getInt(k+"seconds",1200),0,86400),
                Math.clamp(c.getInt(k+"delay",3),0,120),Math.clamp(c.getDouble(k+"heal",7),0.5,40),
                Math.clamp(c.getInt(k+"count",48),1,512),Math.clamp(c.getInt(k+"refill",90),0,3600),
                Math.clamp(c.getInt(k+"start",soup?8:0),0,35),Math.clamp(c.getInt(k+"reward",0),0,35));
    }
}
