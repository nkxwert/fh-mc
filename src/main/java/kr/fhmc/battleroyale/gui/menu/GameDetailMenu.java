package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.TeamColor;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.stats.GamePlayerRecord;
import kr.fhmc.battleroyale.stats.GameRecord;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 판 하나의 상세 기록: 순위대로 모든 참가자 */
public final class GameDetailMenu extends Menu {

    private static final int PER_PAGE = 36;

    private final GameRecord game;
    private final UUID owner;
    private final String ownerName;
    private final int ownerPage;
    private int page;

    private GameDetailMenu(MenuManager menus, Player viewer, GameRecord game, UUID owner, String ownerName, int ownerPage) {
        super(menus, viewer);
        this.game = game;
        this.owner = owner;
        this.ownerName = ownerName;
        this.ownerPage = ownerPage;
    }

    /** owner: 어느 플레이어의 전적에서 들어왔는지(뒤로 가기용) */
    public static void open(MenuManager menus, Player viewer, long gameId, UUID owner, String ownerName, int ownerPage) {
        menus.game().stats().query(db -> db.game(gameId), result -> {
            if (result.isEmpty()) {
                Messages.send(viewer, "<red>판 기록을 찾을 수 없습니다.");
                return;
            }
            if (viewer.isOnline()) {
                menus.open(new GameDetailMenu(menus, viewer, result.get(), owner, ownerName, ownerPage));
            }
        }, e -> Messages.send(viewer, "<red>판 기록을 불러오지 못했습니다."));
    }

    @Override
    protected String title() {
        return "<dark_gray>#" + game.id() + " 판 기록";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        set(4, ItemBuilder.of(Material.FILLED_MAP).name("<gold><bold>#" + game.id() + " 판")
                .lore("<gray>" + StatsMenu.DATE.format(Instant.ofEpochMilli(game.endedAt())),
                        "방식: <white>" + (game.teamGame() ? game.teamCount() + "팀 팀전" : "개인전"),
                        "인원: <white>" + game.players().size() + "명",
                        "길이: <white>" + TimeFormat.clock(game.durationSeconds()),
                        "결과: <white>" + Messages.plainSafe(game.result())).build());

        List<GamePlayerRecord> players = game.players();
        int pages = Math.max(1, (players.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= players.size()) {
                break;
            }
            GamePlayerRecord p = players.get(index);
            String color = "<white>";
            List<String> lore = new ArrayList<>();
            if (p.team() >= 0) {
                List<TeamColor> colors = settings().teamColors();
                TeamColor tc = colors.get(Math.min(p.team(), colors.size() - 1));
                color = tc.tag();
                lore.add("팀: " + tc.tag() + (p.team() + 1) + "팀");
            }
            lore.add("순위: <white>" + p.placement() + "위" + (p.won() ? " <gold>(승리)" : ""));
            lore.add("처치: <white>" + p.kills() + "</white> · 데스: <white>" + p.deaths());
            lore.add("생존: <white>" + TimeFormat.clock(p.survivedSeconds()));
            if (p.mvp()) {
                lore.add("<yellow>⭐ MVP");
            }
            lore.add("");
            lore.add("<white>클릭</white>: 이 플레이어 전적 보기");
            set(9 + i, ItemBuilder.of(PlayerHeads.of(Bukkit.getOfflinePlayer(p.id())))
                    .name("<yellow>" + p.placement() + "위 " + color + Messages.plainSafe(p.name()) + (p.mvp() ? " <yellow>⭐" : ""))
                    .lore(lore).glow(p.id().equals(owner)).build(), click -> {
                playClick();
                StatsMenu.open(menus, viewer, p.id(), p.name(), 0);
            });
        }
        if (page > 0) {
            set(48, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>이전 페이지").build(), click -> {
                page--;
                refreshSoon();
            });
        }
        if (page < pages - 1) {
            set(50, ItemBuilder.of(Material.SPECTRAL_ARROW).name("<yellow>다음 페이지").build(), click -> {
                page++;
                refreshSoon();
            });
        }
        set(45, ItemBuilder.of(Material.ARROW).name("<yellow>뒤로").lore("<gray>" + Messages.plainSafe(ownerName) + "님의 전적").build(), click -> {
            playClick();
            StatsMenu.open(menus, viewer, owner, ownerName, ownerPage);
        });
    }
}
