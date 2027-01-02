package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.SwapMode;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import kr.fhmc.battleroyale.modifier.Modifier;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** 6. 특수 규칙: 규칙 켜기/끄기 + 공격 속도·화로 속도·랜덤 이벤트 간격 */
public final class ModifierMenu extends Menu {

    private static final int[] RULE_SLOTS = {10, 11, 12, 13, 14, 15, 16, 21, 22, 23, 24, 25};
    static final NumberSpec ATTACK_SPEED = NumberSpec.decimal(0.5, 1024, 0.5, 4, 1);
    static final NumberSpec FURNACE_SPEED = NumberSpec.decimal(0.5, 200, 0.5, 10, 1);
    static final NumberSpec EVENT_INTERVAL = NumberSpec.seconds(30, 86400, 30, 300);

    public ModifierMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>특수 규칙";
    }

    @Override
    protected int rows() {
        return 5;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        boolean soup = s.mode().soup();
        int count = soup ? 1 : 0;
        int i = 0;
        for (Modifier modifier : game().modifiers().all()) {
            if (i >= RULE_SLOTS.length) {
                break;
            }
            if (s.isModifierEnabled(modifier.id())) count++;
            toggleButton(RULE_SLOTS[i++], modifier.icon(), modifier.displayName(), modifier.description(),
                    () -> s.isModifierEnabled(modifier.id()), on -> s.setModifierEnabled(modifier.id(), on));
        }

        toggleButton(30, Material.TOTEM_OF_UNDYING, "무승부 허용",
                List.of("끄면 최후 생존전 · 킬타임 무제한 · 부활 없음", "최종 자기장 1×1 · 마지막 1인 또는 팀 승리",
                        "다시 켜면 저장된 시간과 부활 설정이 복구됩니다."),
                () -> !s.mode().survival(), value -> s.option("allow_draw", value));
        set(4, ItemBuilder.of(Material.ENCHANTED_BOOK).name("<gold>특수 규칙 · " + (soup ? "Soup PvP" : "배틀로얄"))
                .lore("켜진 규칙: <white>" + count + "개", "", "규칙은 게임 월드에서만 적용됩니다.").build());
        toggleButton(19, Material.MUSHROOM_STEW, "Soup PvP",
                List.of("기본은 최다 킬 승리 · 무승부를 끄면 최후 생존전",
                        "끄면 배틀로얄 규칙으로 돌아갑니다.", "아래 기능 설정에서 조합법과 부활을 조절하세요."),
                () -> s.mode().soup(), value -> {
                    if (game().isLoading()) { playError(); return; }
                    s.selectSoup(value);
                });
        if (soup) {
            cycleButton(26, Material.FILLED_MAP, "Soup PvP 맵",
                    List.of("버섯 아레나 · 96×96, 대칭 엄폐물과 중앙 광장", "매 판 새로 생성하며 파밍 상자 설정을 따릅니다."),
                    new Boolean[]{false, true}, () -> s.mode().arena(),
                    value -> { if (s.mode().soup()) s.option("arena", value); },
                    arena -> arena ? "버섯 아레나" : "기존 맵 설정");
            if (s.mode().survival()) set(20, ItemBuilder.of(Material.BARRIER)
                    .name("<gray>킬타임 무제한").lore("무승부 허용을 켜야 시간을 바꿀 수 있습니다.").build());
            else numberButton(20, Material.CLOCK, "Soup PvP 경기 시간",
                    List.of("0초는 무제한 · 동점은 무승부", "진행 중에는 게임 제어에서 남은 시간을 변경하세요."),
                    NumberSpec.seconds(0, 86400, 60, 300), () -> s.mode().duration(),
                    value -> { if (s.mode().killRace()) s.option("seconds", (int) value); }, null);
        }

        numberButton(29, Material.NETHERITE_SWORD, "공격 속도",
                List.of("공격 속도 기본값(초당 최대 공격 횟수 기준)", "<white>4</white> = 바닐라(1.9 이후)",
                        "<white>1024</white> = 쿨타임 없음(1.8 방식)"),
                ATTACK_SPEED, s::attackSpeed, s::setAttackSpeed, null);
        numberButton(31, Material.FURNACE, "화로 속도",
                List.of("화로·용광로·훈연기의 제련 속도 배율", "<white>1</white> = 바닐라, <white>2</white> = 2배 빠름"),
                FURNACE_SPEED, s::furnaceSpeed, s::setFurnaceSpeed, v -> FURNACE_SPEED.format(v) + "배");
        numberButton(33, Material.FIREWORK_ROCKET, "랜덤 이벤트 간격",
                List.of("'랜덤 이벤트' 규칙이 켜져 있을 때", "킬타임 중 이벤트가 일어나는 평균 간격(±25%)"),
                EVENT_INTERVAL, s::randomEventSeconds, v -> s.setRandomEventSeconds((int) v), null);

        cycleButton(34, Material.IRON_SPEAR, "무기 스왑", List.of("무기를 바꾼 직후 쿨다운 없이 풀 대미지로 칠 수 있는지",
                        "<dark_gray>26.2부터 바닐라는 바꾼 직후 공격이 약해집니다(창 스왑 막힘)."),
                SwapMode.values(), s::swapMode, s::setSwapMode, SwapMode::displayName);
        set(35, ItemBuilder.of(Material.LADDER).name("<gold>/top 설정")
                .lore("사용: " + (s.topEnabled() ? "<green>켜짐" : "<red>꺼짐"),
                        "단계: <white>" + (s.topInKill() ? "광물 시간 + 킬타임" : "광물 시간만"),
                        "쿨다운: <white>" + (s.topCooldown() == 0 ? "없음" : s.topCooldown() + "초")
                                + "</white> · 판당: <white>" + (s.topMaxUses() == 0 ? "무제한" : s.topMaxUses() + "회"),
                        "", "<white>클릭</white>: 열기").build(), click -> {
            playClick();
            menus.open(new TopMenu(menus, viewer));
        });
        set(28, ItemBuilder.of(Material.COMPARATOR).name("<gold>기능 설정 · " + (soup ? "Soup PvP" : "배틀로얄")).lore("조합법 · 전투 · 부활 · 파밍").build(),
                click -> menus.open(new FeatureMenu(menus, viewer)));
        backButton(36, () -> new MainMenu(menus, viewer));
    }
}
