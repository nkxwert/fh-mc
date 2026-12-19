package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** 특수 규칙 → /top 설정 */
public final class TopMenu extends Menu {

    static final NumberSpec COOLDOWN = NumberSpec.seconds(0, 86400, 5, 30);
    static final NumberSpec MAX_USES = NumberSpec.integer(0, 9999, 1, 5);

    public TopMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>/top 설정";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        set(4, ItemBuilder.of(Material.LADDER).name("<gold>/top").lore("생존자가 <white>/top</white>(또는 /위로)을 입력하면",
                "지금 위치에서 가장 높은 블록 위로 올라갑니다.").build());
        toggleButton(10, Material.LEVER, "/top 사용", List.of("끄면 아무도 /top 을 쓸 수 없습니다."),
                s::topEnabled, s::setTopEnabled);
        toggleButton(12, Material.IRON_SWORD, "킬타임에도 사용", List.of("끄면 광물 시간에만 쓸 수 있습니다."),
                s::topInKill, s::setTopInKill);
        numberButton(14, Material.CLOCK, "쿨다운", List.of("한 번 쓴 뒤 다시 쓰기까지의 시간"),
                COOLDOWN, s::topCooldown, v -> s.setTopCooldown((int) v), v -> v == 0 ? "없음" : (int) v + "초");
        numberButton(16, Material.REPEATER, "판당 횟수", List.of("한 판에 한 사람이 쓸 수 있는 횟수"),
                MAX_USES, s::topMaxUses, v -> s.setTopMaxUses((int) v), v -> v == 0 ? "무제한" : (int) v + "회");
        backButton(18, () -> new ModifierMenu(menus, viewer));
    }
}
