package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** 플레이어 한 명을 고르는 창(부활·텔레포트·탈락 처리 공용) */
public final class PlayerPickMenu extends Menu {

    private static final int PER_PAGE = 45;

    private final String title;
    private final Supplier<List<Player>> candidates;
    private final Function<Player, List<String>> lore;
    private final BiConsumer<PlayerPickMenu, Player> onPick;
    private final Supplier<Menu> back;
    private int page;

    public PlayerPickMenu(MenuManager menus, Player viewer, String title, Supplier<List<Player>> candidates,
                          Function<Player, List<String>> lore, BiConsumer<PlayerPickMenu, Player> onPick, Supplier<Menu> back) {
        super(menus, viewer);
        this.title = title;
        this.candidates = candidates;
        this.lore = lore;
        this.onPick = onPick;
        this.back = back;
    }

    @Override
    protected String title() {
        return "<dark_gray>" + title;
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    public boolean liveRefresh() {
        return true;
    }

    @Override
    protected void draw() {
        List<Player> players = new ArrayList<>(candidates.get());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (players.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        if (players.isEmpty()) {
            set(22, ItemBuilder.of(Material.BARRIER).name("<gray>고를 수 있는 플레이어가 없습니다.").build());
        }
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= players.size()) {
                break;
            }
            Player target = players.get(index);
            set(i, ItemBuilder.of(PlayerHeads.of(target)).name("<white>" + target.getName()).lore(lore.apply(target)).build(),
                    click -> {
                        playClick();
                        onPick.accept(this, target);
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
        backButton(45, back);
    }
}
