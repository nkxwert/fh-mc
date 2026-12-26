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

import java.util.ArrayList;
import java.util.List;

/** 6. 특수 규칙: 규칙 켜기/끄기 + 공격 속도·화로 속도·랜덤 이벤트 간격 */
public final class ModifierMenu extends Menu {

    private static final int[] RULE_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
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
        int count = (int) game().modifiers().all().stream().filter(m -> s.isModifierEnabled(m.id())).count();
        set(4, ItemBuilder.of(Material.ENCHANTED_BOOK).name("<gold>특수 규칙")
                .lore("켜진 규칙: <white>" + count + "개", "", "규칙은 게임 월드에서만 적용됩니다.").build());

        int i = 0;
        for (Modifier modifier : game().modifiers().all()) {
            if (i >= RULE_SLOTS.length) {
                break;
            }
            List<String> lore = new ArrayList<>(modifier.description());
            toggleButton(RULE_SLOTS[i++], modifier.icon(), modifier.displayName(), lore,
                    () -> s.isModifierEnabled(modifier.id()), on -> s.setModifierEnabled(modifier.id(), on));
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
        set(28, ItemBuilder.of(Material.COMPARATOR).name("<gold>기능 설정").lore("조합법 · 전투 · 부활 · 파밍").build(),
                click -> menus.open(new FeatureMenu(menus, viewer, false)));
        backButton(36, () -> new MainMenu(menus, viewer));
    }
}
