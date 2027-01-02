package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Permissions;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/** 관리자 메인 메뉴: 카테고리 선택 */
public final class MainMenu extends Menu {

    private boolean canControl;
    private boolean canEdit;

    public MainMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>배틀로얄 관리";
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    public boolean liveRefresh() {
        return true;
    }

    @Override
    protected void refreshLive() {
        if (canControl != Permissions.canControl(viewer) || canEdit != Permissions.canEditSettings(viewer)) {
            render();
            return;
        }
        var status = StatusIcon.of(game());
        if (!status.equals(getInventory().getItem(4))) getInventory().setItem(4, status);
    }

    @Override
    protected void draw() {
        canControl = Permissions.canControl(viewer);
        canEdit = Permissions.canEditSettings(viewer);
        set(4, StatusIcon.of(game()));
        category(10, Material.LEVER, "게임 제어", "시작 · 일시정지 · 건너뛰기 · 강제 종료",
                canControl, () -> new ControlMenu(menus, viewer));
        boolean settings = canEdit;
        category(11, Material.CLOCK, "진행 설정", "광물 시간 · 킬타임 · 자기장 단계", settings,
                () -> new ProgressMenu(menus, viewer));
        category(12, Material.FILLED_MAP, "맵 설정", "Soup PvP 전용 맵 · 시드 · 크기 · 광물 배율 · 시간대 · 날씨", settings,
                () -> new MapMenu(menus, viewer));
        category(13, Material.WHITE_BANNER, "팀 설정", "개인전/팀전 · 팀 수 · 인원 · 색 · 아군 공격", settings,
                () -> new TeamMenu(menus, viewer));
        category(14, Material.CHEST, "지급품 편집", "아이템 · 레벨 · 포션 효과", settings,
                () -> new KitMenu(menus, viewer, settings().mode().soup()));
        category(15, Material.ENCHANTED_BOOK, "특수 규칙", "Soup PvP · 기능 설정 · 공격 속도 · 화로 속도", settings,
                () -> new ModifierMenu(menus, viewer));
        category(16, Material.BLAZE_ROD, "실시간 개입", "자기장 · 보급 · 부활 · 텔레포트 · 탈락 · 공지",
                canControl, () -> new InterventionMenu(menus, viewer));
        category(22, Material.WRITABLE_BOOK, "프리셋", "설정 전체를 이름 붙여 저장·불러오기", settings,
                () -> new PresetMenu(menus, viewer));
        category(21, Material.CRAFTING_TABLE, "커스텀 조합법", "추가 · 수정 · 활성화 · 삭제", settings,
                () -> new kr.fhmc.battleroyale.craft.RecipeMenu(menus, viewer));
        category(23, Material.OAK_DOOR, "로비 설정", "로비 위치 지정 · 이동 · 초기화", settings,
                () -> new LobbyMenu(menus, viewer));
        closeButton(26);
    }

    private void category(int slot, Material icon, String name, String description, boolean allowed, Supplier<Menu> target) {
        if (!allowed) {
            set(slot, ItemBuilder.of(icon).name("<dark_gray>" + name).lore(description, "", "<red>권한이 없습니다.").build(),
                    click -> {
                        playError();
                        Messages.send(viewer, "<red>권한이 없습니다.");
                    });
            return;
        }
        set(slot, ItemBuilder.of(icon).name("<gold>" + name).lore(description, "", "<white>클릭</white>: 열기").build(),
                click -> {
                    playClick();
                    menus.open(target.get());
                });
    }
}
