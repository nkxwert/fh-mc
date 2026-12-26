package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import kr.fhmc.battleroyale.gui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import java.util.List;
import static kr.fhmc.battleroyale.config.ModeRules.Flag.*;

final class FeatureMenu extends Menu {
    private final boolean fromMode;
    FeatureMenu(MenuManager menus, Player viewer,boolean fromMode) {
        super(menus,viewer);
        this.fromMode=fromMode;
    }
    protected String title() { return "<dark_gray>기능 · "+(settings().mode().soup()?"Soup PvP":"배틀로얄"); }
    protected int rows() { return 6; }
    protected void draw() {
        ModeRules m=settings().mode();
        int slot=0;
        for(Flag f:Flag.values()) {
            List<String> notes=switch(f) {
                case POOL -> List.of("실시간 개입의 보급 후보와 추첨 수를 사용합니다.","같은 아이템을 여러 칸에 넣으면 확률이 올라갑니다.");
                case CACTUS,COCOA,POPPY,DANDELION,BOTH -> List.of("수프 추가 조합법이 켜져 있을 때 그릇과 조합");
                case NO_REGEN -> List.of("특수 규칙의 자연 회복 없음도 확인하세요.");
                case RAPID -> List.of("켰을 때 공격 속도 1024 · 무기 스왑 허용");
                default -> List.of();
            };
            toggleButton(slot++,m.on(f)?Material.LIME_DYE:Material.GRAY_DYE,f.label,notes,
                    ()->m.on(f),v->settings().option(f.key(),v));
        }
        numberButton(28,Material.CLOCK,"부활 대기",List.of(),NumberSpec.seconds(0,120,1,5),m::delay,v->settings().option("delay",(int)v),null);
        numberButton(29,Material.MUSHROOM_STEW,"수프 회복량",List.of("2 = 하트 1개"),NumberSpec.decimal(.5,40,.5,2,1),m::heal,v->settings().option("heal",v),null);
        numberButton(30,Material.BOWL,"시작 및 부활 수프",List.of(),NumberSpec.integer(0,35,1,5),m::startSoups,v->settings().option("start",(int)v),null);
        numberButton(31,Material.IRON_SWORD,"킬 보상 수프",List.of(),NumberSpec.integer(0,35,1,5),m::reward,v->settings().option("reward",(int)v),null);
        numberButton(32,Material.CHEST,"상자 목표 수",List.of("지형에 따라 실제 수가 달라집니다."),NumberSpec.integer(1,512,1,10),m::chests,v->settings().option("count",(int)v),null);
        numberButton(33,Material.HOPPER,"빈 상자 리필 간격",List.of("0초는 리필 없음"),NumberSpec.seconds(0,3600,5,60),m::refill,v->settings().option("refill",(int)v),null);
        backButton(45,()->fromMode?new ModeMenu(menus,viewer):new ModifierMenu(menus,viewer));
    }
}
