package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.gui.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import java.util.List;

final class ModeMenu extends Menu {
    ModeMenu(MenuManager menus, Player viewer) { super(menus,viewer); }
    protected String title() { return "<dark_gray>게임모드"; }
    protected int rows() { return 3; }
    protected void draw() {
        ModeRules mode=settings().mode();
        option(10,Material.DIAMOND_SWORD,false,"배틀로얄","최후 생존자 또는 생존 팀 승리",mode);
        option(12,Material.MUSHROOM_STEW,true,"Soup PvP","제한 시간 동안 최다 킬 · 팀전은 합산",mode);
        if(mode.soup()) numberButton(14,Material.CLOCK,"경기 시간",List.of("0초는 무제한 · 동점은 무승부"),
                NumberSpec.seconds(0,86400,60,300),mode::duration,v->settings().option("seconds",(int)v),null);
        set(16,ItemBuilder.of(Material.COMPARATOR).name("<gold>기능 설정").lore("조합법 · 전투 · 부활 · 파밍").build(),
                click->menus.open(new FeatureMenu(menus,viewer,true)));
        backButton(18,()->new MainMenu(menus,viewer));
    }
    private void option(int slot,Material icon,boolean soup,String name,String text,ModeRules mode) {
        set(slot,ItemBuilder.of(icon).name((mode.soup()==soup?"<green>✔ ":"<gold>")+name)
                .lore(text,"개인전과 팀전은 팀 설정에서 선택합니다.","<gray>다음 경기부터 적용").build(),
                click->{ settings().selectSoup(soup); playClick(); refreshSoon(); });
    }
}
