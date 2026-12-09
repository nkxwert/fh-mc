package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.stats.PlayerGame;
import kr.fhmc.battleroyale.stats.PlayerStats;
import kr.fhmc.battleroyale.stats.StatCategory;
import kr.fhmc.battleroyale.stats.StatsService;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /전적 화면: 누적 전적과 지난 판 목록. 판을 누르면 그 판의 상세 기록을 봅니다. */
public final class StatsMenu extends Menu {

    /** 한 페이지에 보이는 판 수(3~5줄) */
    static final int PER_PAGE = 27;
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.systemDefault());

    /** 비동기로 불러온 화면 데이터 */
    record Data(PlayerStats stats, Map<StatCategory, Integer> ranks, List<PlayerGame> games, int totalGames, int page) {
    }

    private final Data data;

    private StatsMenu(MenuManager menus, Player viewer, Data data) {
        super(menus, viewer);
        this.data = data;
    }

    /** 대상 플레이어의 전적을 불러와 엽니다(page는 0부터). */
    public static void open(MenuManager menus, Player viewer, UUID target, String fallbackName, int page) {
        StatsService stats = menus.game().stats();
        int minGames = menus.settings().kdMinGames();
        stats.query(db -> {
            PlayerStats s = db.player(target).orElse(PlayerStats.empty(target, fallbackName));
            Map<StatCategory, Integer> ranks = new EnumMap<>(StatCategory.class);
            for (StatCategory c : StatCategory.values()) {
                ranks.put(c, db.rank(target, c, minGames));
            }
            int total = db.gameCount(target);
            int pages = Math.max(1, (total + PER_PAGE - 1) / PER_PAGE);
            int p = Math.max(0, Math.min(page, pages - 1));
            return new Data(s, ranks, db.recentGames(target, p * PER_PAGE, PER_PAGE), total, p);
        }, d -> {
            if (viewer.isOnline()) {
                menus.open(new StatsMenu(menus, viewer, d));
            }
        }, e -> Messages.send(viewer, "<red>전적을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요."));
    }

    @Override
    protected String title() {
        return "<dark_gray>" + Messages.plainSafe(data.stats().name()) + "님의 전적";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        PlayerStats s = data.stats();
        set(4, ItemBuilder.of(PlayerHeads.of(Bukkit.getOfflinePlayer(s.id()))).name("<gold><bold>" + Messages.plainSafe(s.name()))
                .lore("판 수: <white>" + s.games() + "</white>  승률: <white>" + percent(s.winRate()),
                        "킬 <white>" + s.kills() + "</white> · 데스 <white>" + s.deaths() + "</white> · K/D <white>" + kd(s.kd()))
                .build());

        set(10, stat(Material.GOLD_INGOT, "승리", s.wins() + "승", StatCategory.WINS));
        set(11, stat(Material.IRON_SWORD, "킬", s.kills() + "킬", StatCategory.KILLS));
        set(12, ItemBuilder.of(Material.SKELETON_SKULL).name("<gold>데스: <white>" + s.deaths()).build());
        List<String> kdLore = new ArrayList<>(rankLore(StatCategory.KD));
        if (data.ranks().get(StatCategory.KD) == 0 && s.games() < settings().kdMinGames()) {
            kdLore.add("<dark_gray>" + settings().kdMinGames() + "판 이상 참가하면 순위에 오릅니다.");
        }
        set(13, ItemBuilder.of(Material.DIAMOND_SWORD).name("<gold>K/D: <white>" + kd(s.kd())).lore(kdLore).build());
        set(14, ItemBuilder.of(Material.CLOCK).name("<gold>판 수: <white>" + s.games())
                .lore("승률 <white>" + percent(s.winRate())).build());
        set(15, ItemBuilder.of(Material.NETHERITE_SWORD).name("<gold>한 판 최다 킬: <white>" + s.bestKills()).build());
        set(16, ItemBuilder.of(Material.BOOK).name("<gold>지난 판 보기")
                .lore("아래 목록에서 판을 누르면", "그 판의 순위와 모든 참가자 기록을 봅니다.").build());

        if (data.games().isEmpty()) {
            set(31, ItemBuilder.of(Material.BARRIER).name("<gray>아직 기록된 판이 없습니다.").build());
        }
        for (int i = 0; i < data.games().size(); i++) {
            PlayerGame g = data.games().get(i);
            set(18 + i, gameIcon(g), click -> {
                playClick();
                GameDetailMenu.open(menus, viewer, g.gameId(), data.stats().id(), data.stats().name(), data.page());
            });
        }

        int pages = Math.max(1, (data.totalGames() + PER_PAGE - 1) / PER_PAGE);
        if (data.page() > 0) {
            set(45, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>최근 판으로").build(), click -> {
                playClick();
                open(menus, viewer, s.id(), s.name(), data.page() - 1);
            });
        }
        set(49, ItemBuilder.of(Material.PAPER).name("<gray>" + (data.page() + 1) + " / " + pages + " 페이지")
                .lore("<dark_gray>전체 " + data.totalGames() + "판").build());
        if (data.page() < pages - 1) {
            set(53, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>이전 판으로").build(), click -> {
                playClick();
                open(menus, viewer, s.id(), s.name(), data.page() + 1);
            });
        }
    }

    private org.bukkit.inventory.ItemStack stat(Material icon, String name, String value, StatCategory category) {
        return ItemBuilder.of(icon).name("<gold>" + name + ": <white>" + value).lore(rankLore(category)).build();
    }

    private List<String> rankLore(StatCategory category) {
        int rank = data.ranks().getOrDefault(category, 0);
        return List.of(rank > 0 ? "<gray>" + category.displayName() + " 순위: <yellow>" + rank + "위" : "<gray>순위 없음");
    }

    private org.bukkit.inventory.ItemStack gameIcon(PlayerGame g) {
        var me = g.me();
        String outcome = g.draw() && me.placement() == 1 ? "<gray>무승부(생존)"
                : me.won() ? "<gold><bold>승리</bold>" : "<white>" + me.placement() + "위</white><gray>/" + g.placementOutOf();
        Material icon = me.won() ? Material.GOLD_INGOT : g.draw() ? Material.GRAY_DYE : Material.PAPER;
        List<String> lore = new ArrayList<>();
        lore.add("결과: " + outcome);
        lore.add("처치 <white>" + me.kills() + "</white> · 생존 <white>" + TimeFormat.clock(me.survivedSeconds()));
        if (me.mvp()) {
            lore.add("<yellow>⭐ 이 판의 MVP");
        }
        lore.add("<dark_gray>" + (g.teamGame() ? g.teamCount() + "팀 팀전" : "개인전") + " · " + g.playerCount() + "명 · "
                + TimeFormat.clock(g.durationSeconds()));
        lore.add("<dark_gray>" + Messages.plainSafe(g.result()));
        lore.add("");
        lore.add("<white>클릭</white>: 이 판 자세히 보기");
        return ItemBuilder.of(icon).name("<yellow>#" + g.gameId() + " <gray>" + DATE.format(Instant.ofEpochMilli(g.endedAt())))
                .lore(lore).glow(me.mvp()).build();
    }

    static String kd(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value);
    }
}
