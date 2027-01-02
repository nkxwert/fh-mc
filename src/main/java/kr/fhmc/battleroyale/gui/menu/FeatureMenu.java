package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import kr.fhmc.battleroyale.gui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import java.util.List;
import static kr.fhmc.battleroyale.config.ModeRules.Flag.*;

final class FeatureMenu extends Menu {
    FeatureMenu(MenuManager menus, Player viewer) {
        super(menus,viewer);
    }
    protected String title() { return "<dark_gray>기능 · "+(settings().mode().soup()?"Soup PvP":"배틀로얄"); }
    protected int rows() { return 6; }
    protected void draw() {
        ModeRules m=settings().mode();
        int slot=0;
        for(Flag f:Flag.values()) {
            if (f == ALLOW_DRAW || f == KEEP_INVENTORY || f == INSTANT_RESPAWN || f == RECIPE_CHAT
                    || f == RECIPE_TOAST || f == RECIPE_BOOK || f == BLOCK_HIT || f == ARENA || f == NO_OFFHAND || f == WEAK_AXES || f == UNLIMITED_DURABILITY) continue;
            if (m.survival() && (f == RESPAWN || f == BORDER)) {
                locked(slot++, f.label + (f == BORDER ? " · 항상 켜짐" : " · 사용 불가"));
                continue;
            }
            List<String> notes=switch(f) {
                case POOL -> List.of("실시간 개입의 보급 후보와 추첨 수를 사용합니다.","같은 아이템을 여러 칸에 넣으면 확률이 올라갑니다.");
                case CACTUS,COCOA,POPPY,DANDELION,BOTH -> List.of("수프 추가 조합법이 켜져 있을 때 그릇과 조합");
                case NO_REGEN -> List.of("특수 규칙의 자연 회복 없음도 확인하세요.");
                case NO_CRAWL -> List.of("머리에 흑요석이 생기면 제자리에서 서 있는 자세를 유지합니다.", "수영과 나무 아래 이동은 허용합니다.");
                case RAPID -> List.of("켰을 때 공격 속도 1024 · 무기 스왑 허용");
                default -> List.of();
            };
            toggleButton(slot++,m.on(f)?Material.LIME_DYE:Material.GRAY_DYE,f.label,notes,
                    ()->m.on(f),v->settings().option(f.key(),v));
        }
        if (m.soup()) {
            if (m.survival()) locked(23, "즉시 리스폰");
            else toggleButton(23, Material.TOTEM_OF_UNDYING, INSTANT_RESPAWN.label,
                    List.of("무한 부활을 켜면 관전 대기 없이 출발 지점에 복귀합니다.",
                            "끄면 저장된 부활 대기 시간을 사용합니다.",
                            m.on(RESPAWN) ? "인벤세이브 설정은 그대로 적용됩니다." : "<red>현재 무한 부활이 꺼져 있습니다."),
                    () -> settings().mode().on(INSTANT_RESPAWN),
                    value -> { if (settings().mode().soup()) settings().option(INSTANT_RESPAWN.key(), value); });
            toggleButton(22, Material.ENDER_CHEST, KEEP_INVENTORY.label,
                    List.of("사망해도 소지품, 갑옷, 보조 손, 경험치를 유지합니다.",
                            "부활 시 지급품과 수프를 다시 받지 않습니다.",
                            "경기 종료 시 로비 초기화는 그대로 적용됩니다."),
                    () -> settings().mode().keepInventory(),
                    value -> { if (settings().mode().soup()) settings().option(KEEP_INVENTORY.key(), value); });
        }
        if (m.survival()) locked(28, "부활 대기");
        else numberButton(28,Material.CLOCK,"부활 대기",m.instantRespawn() ? List.of("즉시 리스폰을 끄면 적용됩니다.") : List.of(),NumberSpec.seconds(0,120,1,5),m::delay,v->settings().option("delay",(int)v),null);
        numberButton(29,Material.MUSHROOM_STEW,"수프 회복량",List.of("2 = 하트 1개"),NumberSpec.decimal(.5,40,.5,2,1),m::heal,v->settings().option("heal",v),null);
        numberButton(30,Material.BOWL,m.keepInventory() ? "시작 수프" : "시작 및 부활 수프",List.of(),NumberSpec.integer(0,35,1,5),m::startSoups,v->settings().option("start",(int)v),null);
        numberButton(31,Material.IRON_SWORD,"킬 보상 수프",List.of(),NumberSpec.integer(0,35,1,5),m::reward,v->settings().option("reward",(int)v),null);
        numberButton(32,Material.CHEST,"상자 목표 수",List.of("지형에 따라 실제 수가 달라집니다."),NumberSpec.integer(1,512,1,10),m::chests,v->settings().option("count",(int)v),null);
        numberButton(33,Material.HOPPER,"빈 상자 리필 간격",List.of("0초는 리필 없음"),NumberSpec.seconds(0,3600,5,60),m::refill,v->settings().option("refill",(int)v),null);
        display(37, Material.PAPER, RECIPE_CHAT, "재료를 주웠을 때 채팅에 제작 추천을 표시합니다.");
        display(38, Material.KNOWLEDGE_BOOK, RECIPE_TOAST, "새 조합법을 발견하면 화면에 알림을 띄웁니다.");
        display(39, Material.BOOK, RECIPE_BOOK, "경기 지급품에 조합법 도감을 넣습니다.");
        rule(40, Material.DIAMOND_SWORD, BLOCK_HIT, "검 우클릭 방어 모션 · 0.25초 동안 정면 근접 공격 1회 피해 절반 · 재사용 0.5초");
        rule(41, Material.SHIELD, NO_OFFHAND, "F키와 보조 손 장착을 막고 왼손 지급품은 가방에 넣습니다.");
        rule(42, Material.IRON_AXE, WEAK_AXES, "일반 근접 공격 시 같은 재질의 검보다 기본 피해가 1 낮습니다.");
        rule(43, Material.ANVIL, UNLIMITED_DURABILITY, "무기, 도구, 갑옷의 사용 내구도가 줄지 않습니다.");
        backButton(45,()->new ModifierMenu(menus,viewer));
    }

    private void locked(int slot, String name) {
        set(slot, ItemBuilder.of(Material.BARRIER).name("<gray>" + name)
                .lore("최후 생존전은 부활 없이 자기장을 줄입니다.", "무승부 허용을 켜면 다시 설정할 수 있습니다.").build());
    }

    private void rule(int slot, Material icon, Flag flag, String description) {
        toggleButton(slot, icon, flag.label, List.of(description),
                () -> settings().mode().on(flag), value -> settings().option(flag.key(), value));
    }

    private void display(int slot, Material icon, Flag flag, String description) {
        toggleButton(slot, icon, flag.label, List.of(description, "꺼도 제작과 /조합법은 사용할 수 있습니다."),
                () -> settings().mode().on(flag), value -> settings().option(flag.key(), value));
    }
}
