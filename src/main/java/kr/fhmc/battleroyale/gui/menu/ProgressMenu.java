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

    static final NumberSpec PREP = NumberSpec.seconds(10, 86400, 30, 300);
    static final NumberSpec KILL = NumberSpec.seconds(10, 86400, 60, 300);
    static final NumberSpec END = NumberSpec.seconds(0, 3600, 1, 5);
    static final NumberSpec RECONNECT = NumberSpec.seconds(0, 86400, 10, 60);
    static final NumberSpec MIN_PLAYERS = NumberSpec.integer(1, 1000, 1, 5);
    static final NumberSpec BORDER_START = NumberSpec.integer(0, 60000, 50, 500);
    static final NumberSpec RETURN = NumberSpec.seconds(0, 600, 1, 5);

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
        if (s.mode().survival()) set(11, ItemBuilder.of(Material.BARRIER).name("<gray>킬타임 무제한")
                .lore("최후 생존전 · 무승부 허용을 켜면 시간 설정이 복구됩니다.").build());
        else if (s.mode().soup()) numberButton(11, Material.CLOCK, "Soup PvP 경기 시간", List.of("0초는 무제한"),
                NumberSpec.seconds(0,86400,60,300), () -> s.mode().duration(),
                v -> { if (s.mode().killRace()) s.option("seconds",(int)v); }, null);
        else numberButton(11, Material.IRON_SWORD, "킬타임", List.of("PvP가 허용되는 시간", "끝날 때까지 승부가 안 나면 무승부"),
                KILL, s::killSeconds, v -> s.setKillSeconds((int) v), null);
        numberButton(12, Material.FIREWORK_ROCKET, "종료 연출 시간", List.of("승리 연출 후 로비로 돌아가기까지"),
                END, s::endSeconds, v -> s.setEndSeconds((int) v),
                v -> v == 0 ? "무제한 (/br 종료로 로비 이동)" : TimeFormat.korean((int) v));
        toggleButton(16, Material.FIREWORK_STAR, "승리 폭죽", List.of("게임이 끝나면 승리자 주변에 폭죽을 터뜨립니다."),
                s::endFireworks, s::setEndFireworks);
        numberButton(13, Material.ENDER_PEARL, "재접속 대기", List.of("킬타임 중 접속이 끊긴 참가자를", "탈락시키기 전까지 기다리는 시간"),
                RECONNECT, s::reconnectSeconds, v -> s.setReconnectSeconds((int) v),
                v -> v == 0 ? "즉시 탈락" : TimeFormat.korean((int) v));
        numberButton(14, Material.COMPASS, "이탈 복귀", List.of("살아 있는 참가자가 게임 월드 밖(로비 등)으로", "나가면 이 시간 뒤 원래 자리로 되돌립니다.",
                        "<dark_gray>밖에서 죽어도 탈락은 그대로 처리됩니다."),
                RETURN, s::returnSeconds, v -> s.setReturnSeconds((int) v),
                v -> v == 0 ? "되돌리지 않음" : (int) v + "초 뒤");
        numberButton(15, Material.ARMOR_STAND, "최소 인원", List.of("게임을 시작할 수 있는 최소 접속자 수"),
                MIN_PLAYERS, s::minPlayers, v -> s.setMinPlayers((int) v), v -> (int) v + "명");

        numberButton(19, Material.GLASS, "자기장 시작 크기", List.of("킬타임이 시작될 때 자기장 한 변의 길이", "0이면 맵 크기와 같습니다."),
                BORDER_START, s::rawBorderStartSize, s::setBorderStartSize,
                v -> v == 0 ? "맵 크기와 같음 (" + s.mapSize() + ")" : String.valueOf((int) v));
        set(21, ItemBuilder.of(Material.REDSTONE_BLOCK).name("<gold>자기장 고급 설정").lore(
                "거리 비례 피해: <white>" + BorderAdvancedMenu.DAMAGE.format(s.borderDamageAmount()),
                "기본 피해: <white>" + (s.borderBaseDamage() == 0 ? "없음" : BorderAdvancedMenu.DAMAGE.format(s.borderBaseDamage())),
                "피해 없는 거리: <white>" + (int) s.borderDamageBuffer() + "블록",
                "경고: <white>" + s.borderWarningDistance() + "블록 · " + s.borderWarningSeconds() + "초",
                "자기장 밖 알림: " + (s.borderOutsideAlert() ? "<green>켜짐" : "<red>꺼짐"),
                "",
                "<white>클릭</white>: 열기").build(), click -> {
            playClick();
            menus.open(new BorderAdvancedMenu(menus, viewer));
        });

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
        var round = kr.fhmc.battleroyale.game.RoundConfig.of(s);
        BorderSchedule schedule = new BorderSchedule(round.borderStartSize(), round.borderPhases());
        List<String> lore = new ArrayList<>();
        lore.add("광물 시간 <white>" + TimeFormat.korean(round.prepSeconds()) + "</white> → 킬타임 <white>" + (round.killSeconds()==0 ? "무제한" : TimeFormat.korean(round.killSeconds())));
        lore.add("자기장: <white>" + (int) schedule.startSize() + " → " + (int) schedule.finalSize()
                + "</white> <dark_gray>(" + round.borderPhases().size() + "단계, " + TimeFormat.korean(schedule.totalSeconds()) + ")");
        if (round.killSeconds() > 0 && schedule.totalSeconds() > round.killSeconds()) {
            lore.add("<red>⚠ 자기장 단계가 킬타임보다 깁니다.");
            lore.add("<red>  마지막 축소가 끝나기 전에 게임이 끝납니다.");
        }
        return lore;
    }
}
