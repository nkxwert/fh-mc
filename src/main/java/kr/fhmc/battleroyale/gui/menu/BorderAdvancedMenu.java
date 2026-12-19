package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** 진행 설정 → 자기장 고급 설정: 피해와 경고 */
public final class BorderAdvancedMenu extends Menu {

    static final NumberSpec DAMAGE = NumberSpec.decimal(0, 1000, 0.5, 2, 1);
    static final NumberSpec BUFFER = NumberSpec.integer(0, 30000, 1, 10);
    static final NumberSpec BASE_DAMAGE = NumberSpec.decimal(0, 1000, 0.5, 2, 1);
    static final NumberSpec WARNING_DISTANCE = NumberSpec.integer(0, 30000, 1, 10);
    static final NumberSpec WARNING_SECONDS = NumberSpec.seconds(0, 3600, 5, 30);

    public BorderAdvancedMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>자기장 고급 설정";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        set(4, ItemBuilder.of(Material.REDSTONE_BLOCK).name("<gold>자기장 고급 설정").lore(
                "자기장 밖 피해와 경고 방식을 정합니다.",
                "자기장 피해로 죽으면 사망 원인은 <white>자기장</white>으로 표시되고 탈락합니다.").build());

        numberButton(10, Material.REDSTONE, "거리 비례 피해", List.of("자기장 밖 1블록당 초당 피해(바닐라 방식)",
                        "멀리 나갈수록 세집니다."),
                DAMAGE, s::borderDamageAmount, s::setBorderDamageAmount, null);
        numberButton(11, Material.BLAZE_POWDER, "기본 피해", List.of("자기장 밖에 있으면 거리와 상관없이", "매초 추가로 받는 피해",
                        "<dark_gray>경계에 붙어 버티는 것을 막습니다."),
                BASE_DAMAGE, s::borderBaseDamage, s::setBorderBaseDamage, v -> v == 0 ? "없음" : DAMAGE.format(v));
        numberButton(12, Material.FEATHER, "피해 없는 거리", List.of("자기장 밖으로 나가도", "이 거리까지는 피해가 없습니다."),
                BUFFER, s::borderDamageBuffer, s::setBorderDamageBuffer, v -> (int) v + "블록");

        numberButton(14, Material.RED_STAINED_GLASS_PANE, "경고 거리", List.of("자기장과 이 거리 안으로 가까워지면", "화면 가장자리가 붉어집니다."),
                WARNING_DISTANCE, s::borderWarningDistance, v -> s.setBorderWarningDistance((int) v),
                v -> v == 0 ? "끔" : (int) v + "블록");
        numberButton(15, Material.CLOCK, "경고 시간", List.of("줄어드는 자기장이 이 시간 안에", "닿을 위치에 있어도 경고합니다."),
                WARNING_SECONDS, s::borderWarningSeconds, v -> s.setBorderWarningSeconds((int) v),
                v -> v == 0 ? "끔" : (int) v + "초");
        toggleButton(16, Material.BELL, "자기장 밖 알림", List.of("자기장 밖에 있는 생존자에게", "\"⚠ 자기장 밖!\" 액션바와 소리"),
                s::borderOutsideAlert, s::setBorderOutsideAlert);

        backButton(27, () -> new ProgressMenu(menus, viewer));
    }
}
