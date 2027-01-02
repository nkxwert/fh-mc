package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TimeMode;
import kr.fhmc.battleroyale.config.WeatherMode;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.NumberSpec;
import org.bukkit.Difficulty;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** 3. 맵 설정: 시드, 크기, 광물 배율, 시간대, 날씨, 난이도, 스폰 간격 */
public final class MapMenu extends Menu {

    static final NumberSpec MAP_SIZE = NumberSpec.integer(100, 60000, 50, 500);
    static final NumberSpec ORE_DROP = NumberSpec.decimal(1, 100, 0.5, 5, 1);
    static final NumberSpec ORE = NumberSpec.decimal(0, 100, 0.25, 1, 2);
    static final NumberSpec SPAWN_DISTANCE = NumberSpec.integer(0, 30000, 10, 50);

    public MapMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>맵 설정";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        if (s.mode().soup()) soupMapButton(4);
        else set(4, ItemBuilder.of(Material.MUSHROOM_STEW).name("<gold>Soup PvP 전용 맵 · 버섯 아레나")
                .lore("특수 규칙에서 Soup PvP를 켜면 여기서 선택할 수 있습니다.",
                        "<white>클릭</white> 특수 규칙 열기").build(),
                click -> menus.open(new ModifierMenu(menus, viewer)));

        if (s.mode().arena()) {
            set(10, ItemBuilder.of(Material.RED_MUSHROOM_BLOCK).name("<gold>버섯 아레나")
                    .lore("고정 지형 · 일반 지형으로 바꾸면 시드 설정이 복원됩니다.").build());
            set(11, ItemBuilder.of(Material.MAP).name("<gold>맵 크기 · 96 × 96 고정").build());
            set(12, ItemBuilder.of(Material.BARRIER).name("<gray>아레나는 광물을 생성하지 않습니다.").build());
        } else {
            seedButton(10, s);
            numberButton(11, Material.MAP, "맵 크기", List.of("광물 시간의 월드보더 한 변 길이", "랜덤 TP도 이 안에서 이뤄집니다."),
                    MAP_SIZE, s::mapSize, v -> s.setMapSize((int) v), v -> (int) v + " × " + (int) v);
            numberButton(12, Material.DIAMOND_ORE, "광물 배율", List.of("1 = 바닐라, 2 = 약 두 배, 0.5 = 약 절반"),
                    ORE, s::oreMultiplier, s::setOreMultiplier, v -> "×" + ORE.format(v));
        }
        cycleButton(13, Material.CLOCK, "시간대", List.of(), TimeMode.values(), s::timeMode, s::setTimeMode, TimeMode::displayName);
        cycleButton(14, Material.WATER_BUCKET, "날씨", List.of(), WeatherMode.values(), s::weatherMode, s::setWeatherMode, WeatherMode::displayName);
        cycleButton(15, Material.ZOMBIE_HEAD, "난이도", List.of("몬스터 세기와 허기 속도"), Difficulty.values(),
                s::difficulty, s::setDifficulty, MapMenu::difficultyName);
        if (s.mode().arena()) set(16, ItemBuilder.of(Material.COMPASS)
                .name("<gold>스폰 최소 거리 · " + Math.min(16, s.spawnMinDistance()) + "블록")
                .lore("아레나는 최대 16블록까지 적용됩니다.").build());
        else numberButton(16, Material.COMPASS, "스폰 최소 거리", List.of("랜덤 TP 때 참가자끼리 떨어지는 최소 거리", "자리가 부족하면 자동으로 조금씩 줄입니다."),
                SPAWN_DISTANCE, s::spawnMinDistance, v -> s.setSpawnMinDistance((int) v), v -> (int) v + "블록");
        numberButton(20, Material.RAW_IRON, "광물 드롭 배율", List.of("광석 하나를 캘 때 나오는 개수 배율",
                        "1 = 바닐라, 2 = 두 배", "<dark_gray>광물 배율은 광석 수, 이것은 캘 때 나오는 개수입니다.",
                        "<dark_gray>자동 제련·행운·광물 2배 규칙과 함께 적용됩니다."),
                ORE_DROP, s::oreDropMultiplier, s::setOreDropMultiplier, v -> "×" + ORE_DROP.format(v));
        toggleButton(19, Material.NETHERRACK, "지옥 허용", List.of("켜면 판마다 전용 지옥을 만들고 포탈로 오갈 수 있습니다.",
                        "지옥 자기장은 지상의 1/8 크기로 함께 줄어듭니다.", "<dark_gray>게임 시작이 몇 초 늦어질 수 있습니다."),
                s::allowNether, s::setAllowNether);

        backButton(27, () -> new MainMenu(menus, viewer));
    }

    private void seedButton(int slot, GameSettings s) {
        List<String> lore = new ArrayList<>();
        lore.add("같은 시드면 같은 지형이 만들어집니다.");
        lore.add("");
        lore.add("현재: <yellow>" + (s.isRandomSeed() ? "랜덤 (매 판 다름)" : s.seed()));
        lore.add("");
        lore.add("<white>좌클릭</white>: 랜덤으로");
        lore.add("<white>우클릭</white>, <white><key:key.drop></white>, <white>숫자키</white>: 시드 직접 입력");
        lore.addAll(nextGameNote());
        set(slot, ItemBuilder.of(Material.WHEAT_SEEDS).name("<gold>시드").lore(lore).glow(!s.isRandomSeed()).build(), click -> {
            if (click == ClickType.LEFT) {
                s.setSeed("random");
                playClick();
            } else if (click == ClickType.RIGHT || click == ClickType.DROP || click == ClickType.CONTROL_DROP
                    || click == ClickType.NUMBER_KEY) {
                menus.input(viewer, "<gold>시드</gold>를 입력하세요. <gray>숫자 또는 문자, <white>랜덤</white>을 입력하면 매 판 무작위", text -> {
                    if (text.length() > 64) {
                        return "64자 이하로 입력해 주세요.";
                    }
                    s.setSeed(text.equals("랜덤") ? "random" : text);
                    return null;
                }, this);
            }
        });
    }

    static String difficultyName(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> "평화로움";
            case EASY -> "쉬움";
            case NORMAL -> "보통";
            case HARD -> "어려움";
        };
    }
}
