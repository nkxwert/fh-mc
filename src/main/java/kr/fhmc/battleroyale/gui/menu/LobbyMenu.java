package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** 로비 설정: 로비 위치 지정·이동·초기화 */
public final class LobbyMenu extends Menu {

    public LobbyMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>로비 설정";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        GameSettings s = settings();
        Location spawn = s.lobbySpawn();
        String where = spawn.getWorld().getName() + " " + spawn.getBlockX() + ", " + spawn.getBlockY() + ", " + spawn.getBlockZ();
        set(4, ItemBuilder.of(Material.OAK_DOOR).name("<gold>로비").lore(
                "현재: <white>" + Messages.plainSafe(where),
                s.hasLobbyLocation() ? "<gray>(지정한 위치)" : "<gray>(월드 기본 스폰)").build());
        set(11, ItemBuilder.of(Material.LODESTONE).name("<green>지금 위치를 로비로")
                .lore("서 있는 자리와 바라보는 방향을", "로비 도착 지점으로 저장합니다.").build(), click -> {
            if (game().isAliveParticipant(viewer) || game().worlds().isGameWorld(viewer.getWorld())) {
                playError();
                Messages.send(viewer, "<red>게임 월드에서는 로비를 정할 수 없습니다.");
                return;
            }
            s.setLobbyLocation(viewer.getLocation());
            playClick();
            Messages.send(viewer, "<green>지금 위치를 로비로 정했습니다.");
        });
        set(13, ItemBuilder.of(Material.ENDER_PEARL).name("<gold>로비로 이동")
                .lore("로비 도착 지점으로 이동합니다.", "<dark_gray>게임 중인 생존자는 쓸 수 없습니다.").build(), click -> {
            if (game().isAliveParticipant(viewer)) {
                playError();
                Messages.send(viewer, "<red>게임 중인 생존자는 로비로 이동할 수 없습니다.");
                return;
            }
            viewer.closeInventory();
            viewer.teleport(s.lobbySpawn());
        });
        set(15, ItemBuilder.of(Material.BARRIER).name("<red>로비 위치 초기화")
                .lore("지정한 위치를 지우고", "로비 월드의 기본 스폰을 씁니다.").build(), click -> {
            s.clearLobbyLocation();
            playClick();
        });
        backButton(18, () -> new MainMenu(menus, viewer));
    }
}
