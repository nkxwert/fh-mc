package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 2. 진행 설정: 단계별 시간, 최소 인원, 자기장 */
public final class ProgressMenu extends Menu {

    static final NumberSpec PREP = NumberSpec.seconds(10, 7200, 30, 300);
    static final NumberSpec KILL = NumberSpec.seconds(10, 14400, 60, 300);
    static final NumberSpec END = NumberSpec.seconds(3, 120, 1, 5);
    static final NumberSpec RECONNECT = NumberSpec.seconds(0, 1800, 10, 60);
    static final NumberSpec MIN_PLAYERS = NumberSpec.integer(1, 100, 1, 5);
    static final NumberSpec BORDER_START = NumberSpec.integer(0, 20000, 50, 500);
    static final NumberSpec DAMAGE = NumberSpec.decimal(0, 100, 0.5, 2, 1);
    static final NumberSpec BUFFER = NumberSpec.integer(0, 1000, 1, 10);

    public ProgressMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>진행 설정";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        set(4, ItemBuilder.of(Material.CLOCK).name("<gold>진행 설정").lore(summary(s)).build());

        numberButton(10, Material.IRON_PICKAXE, "광물 시간", List.of("PvP 없이 자원을 모으는 시간"),
                PREP, s::prepSeconds, v -> s.setPrepSeconds((int) v), null);
        numberButton(11, Material.IRON_SWORD, "킬타임", List.of("PvP가 허용되는 시간", "끝날 때까지 승부가 안 나면 무승부"),
                KILL, s::killSeconds, v -> s.setKillSeconds((int) v), null);
        numberButton(12, Material.FIREWORK_ROCKET, "종료 연출 시간", List.of("승리 연출 후 로비로 돌아가기까지"),
                END, s::endSeconds, v -> s.setEndSeconds((int) v), null);
        numberButton(13, Material.ENDER_PEARL, "재접속 대기", List.of("킬타임 중 접속이 끊긴 참가자를", "탈락시키기 전까지 기다리는 시간"),
                RECONNECT, s::reconnectSeconds, v -> s.setReconnectSeconds((int) v),
                v -> v == 0 ? "즉시 탈락" : TimeFormat.korean((int) v));
        numberButton(15, Material.ARMOR_STAND, "최소 인원", List.of("게임을 시작할 수 있는 최소 접속자 수"),
                MIN_PLAYERS, s::minPlayers, v -> s.setMinPlayers((int) v), v -> (int) v + "명");

        numberButton(19, Material.GLASS, "자기장 시작 크기", List.of("킬타임이 시작될 때 자기장 한 변의 길이", "0이면 맵 크기와 같습니다."),
                BORDER_START, s::rawBorderStartSize, s::setBorderStartSize,
                v -> v == 0 ? "맵 크기와 같음 (" + s.mapSize() + ")" : String.valueOf((int) v));
        numberButton(20, Material.REDSTONE, "자기장 피해량", List.of("자기장 밖에서 1블록당 초당 피해"),
                DAMAGE, s::borderDamageAmount, s::setBorderDamageAmount, null);
        numberButton(21, Material.FEATHER, "피해 없는 거리", List.of("자기장 밖으로 나가도", "이 거리까지는 피해가 없습니다."),
                BUFFER, s::borderDamageBuffer, s::setBorderDamageBuffer, v -> (int) v + "블록");

        List<String> phaseLore = new ArrayList<>(summary(s));
        phaseLore.add("");
        phaseLore.add("<white>클릭</white>: 단계별 축소 편집");
        set(23, ItemBuilder.of(Material.BEACON).name("<gold>자기장 단계 편집").lore(phaseLore).build(), click -> {
            playClick();
            menus.open(new BorderPhaseListMenu(menus, viewer));
        });

        backButton(27, () -> new MainMenu(menus, viewer));
    }

    /** 자기장 일정 요약(킬타임 안에 끝나는지 포함) */
    static List<String> summary(GameSettings s) {
        BorderSchedule schedule = new BorderSchedule(s.borderStartSize(), s.borderPhases());
        List<String> lore = new ArrayList<>();
        lore.add("광물 시간 <white>" + TimeFormat.korean(s.prepSeconds()) + "</white> → 킬타임 <white>" + TimeFormat.korean(s.killSeconds()));
        lore.add("자기장: <white>" + (int) schedule.startSize() + " → " + (int) schedule.finalSize()
                + "</white> <dark_gray>(" + s.borderPhases().size() + "단계, " + TimeFormat.korean(schedule.totalSeconds()) + ")");
        if (schedule.totalSeconds() > s.killSeconds()) {
            lore.add("<red>⚠ 자기장 단계가 킬타임보다 깁니다.");
            lore.add("<red>  마지막 축소가 끝나기 전에 게임이 끝납니다.");
        }
        return lore;
    }
}
