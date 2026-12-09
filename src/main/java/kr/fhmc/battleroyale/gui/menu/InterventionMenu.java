package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.modifier.Modifier;
import kr.fhmc.battleroyale.modifier.RandomEventsModifier;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Permissions;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 7. 실시간 개입: 게임 도중 관리자가 직접 개입합니다. */
public final class InterventionMenu extends Menu {

    private static final String[] EVENT_NAMES = {"보급 상자", "위치 공개(발광)", "축복(재생·저항)"};

    public InterventionMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    @Override
    protected String title() {
        return "<dark_gray>실시간 개입";
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    public boolean liveRefresh() {
        return true;
    }

    @Override
    protected void draw() {
        set(4, StatusIcon.of(game()));
        boolean running = game().state().isRunning();
        String needGame = running ? "" : "<red>게임 중에만 쓸 수 있습니다.";

        action(10, Material.BEACON, "자기장 강제 축소", List.of("목표 크기와 시간을 정해 즉시 줄입니다.", needGame), running,
                click -> menus.open(new ForceBorderMenu(menus, viewer)));

        action(11, Material.CHEST_MINECART, "보급 상자 투하",
                List.of("<white>좌클릭</white>: 자기장 안 무작위 위치", "<white>우클릭</white>: 내 위치", needGame), running, click -> {
                    if (click.isRightClick()) {
                        World world = game().worlds().current();
                        if (world == null || !Worlds.same(viewer.getWorld(), world)) {
                            playError();
                            Messages.send(viewer, "<red>게임 월드에 있어야 합니다.");
                            return;
                        }
                        game().supply().dropAt(world, viewer.getLocation().getBlockX(), viewer.getLocation().getBlockZ());
                    } else if (!game().supply().dropRandom()) {
                        playError();
                        Messages.send(viewer, "<red>보급 상자를 떨어뜨릴 수 없습니다.");
                    }
                });

        boolean settingsAllowed = Permissions.canEditSettings(viewer);
        set(12, ItemBuilder.of(Material.ENDER_CHEST).name(settingsAllowed ? "<gold>보급 상자 내용물" : "<dark_gray>보급 상자 내용물")
                .lore("후보 <white>" + settings().supply().pool().size() + "개</white> 중 <white>"
                                + settings().supply().picks() + "개</white>를 무작위로 넣습니다.", "",
                        settingsAllowed ? "<white>클릭</white>: 편집" : "<red>설정 권한이 필요합니다.").build(), click -> {
            if (!settingsAllowed) {
                playError();
                return;
            }
            if (!menus.lockKitEditor(viewer)) {
                playError();
                Messages.send(viewer, "<red><name>님이 아이템을 편집하고 있습니다.", ph("name", menus.kitEditorName()));
                return;
            }
            playClick();
            menus.open(new SupplyLootEditor(menus, viewer));
        });

        action(13, Material.TOTEM_OF_UNDYING, "부활", List.of("탈락한 참가자를 지급품과 함께", "자기장 안 무작위 위치에 되살립니다.", needGame),
                running, click -> menus.open(new PlayerPickMenu(menus, viewer, "부활시킬 참가자",
                        () -> players(false), p -> List.of("<gray>탈락함", "", "<white>클릭</white>: 부활"),
                        (menu, target) -> {
                            game().revive(viewer, target.getUniqueId());
                            menu.render();
                        }, () -> new InterventionMenu(menus, viewer))));

        action(14, Material.ENDER_PEARL, "텔레포트", List.of("생존 참가자 목록에서 골라", "대상에게 이동하거나 내 위치로 데려옵니다.", needGame),
                running, click -> menus.open(new TeleportMenu(menus, viewer)));

        action(15, Material.SKELETON_SKULL, "탈락 처리", List.of("생존 참가자를 즉시 탈락시킵니다.", "아이템은 그 자리에 떨어집니다.", needGame),
                running, click -> menus.open(new PlayerPickMenu(menus, viewer, "탈락시킬 참가자",
                        () -> players(true), p -> List.of("<white>클릭</white>: 탈락 처리(확인 창)"),
                        (menu, target) -> menus.open(new ConfirmMenu(menus, viewer, target.getName() + "님을 탈락시킬까요?",
                                () -> game().adminEliminate(viewer, target.getUniqueId()),
                                () -> new InterventionMenu(menus, viewer))),
                        () -> new InterventionMenu(menus, viewer))));

        action(16, Material.BELL, "공지", List.of("모든 플레이어에게 채팅과 화면 제목으로 알립니다."), true,
                click -> menus.input(viewer, "<gold>공지</gold> 내용을 입력하세요.", text -> {
                    if (text.isBlank()) {
                        return "내용이 비어 있습니다.";
                    }
                    game().announce(text);
                    return null;
                }, this));

        RandomEventsModifier events = randomEvents();
        List<String> eventLore = new ArrayList<>();
        eventLore.add("<white>좌클릭</white>/<white>우클릭</white>: 이벤트 선택  <white>Shift+클릭</white>: 실행");
        eventLore.add("");
        for (int i = 0; i < EVENT_NAMES.length; i++) {
            eventLore.add((i == selectedEvent ? "<yellow>▶ " : "<dark_gray>  ") + EVENT_NAMES[i]);
        }
        if (!running) {
            eventLore.add("");
            eventLore.add(needGame);
        }
        set(22, ItemBuilder.of(Material.FIREWORK_ROCKET).name((running ? "<gold>" : "<dark_gray>") + "랜덤 이벤트 즉시 실행")
                .lore(eventLore).build(), click -> {
            if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
                if (!running || game().state() != GameState.KILL && game().state() != GameState.PREP) {
                    playError();
                    return;
                }
                events.trigger(selectedEvent);
                playClick();
            } else if (click.isLeftClick()) {
                selectedEvent = (selectedEvent + 1) % EVENT_NAMES.length;
                playClick();
                refreshSoon();
            } else if (click.isRightClick()) {
                selectedEvent = (selectedEvent + EVENT_NAMES.length - 1) % EVENT_NAMES.length;
                playClick();
                refreshSoon();
            }
        });

        backButton(27, () -> new MainMenu(menus, viewer));
    }

    private int selectedEvent;

    private void action(int slot, Material icon, String name, List<String> lore, boolean enabled, ClickHandler handler) {
        List<String> lines = new ArrayList<>(lore);
        lines.removeIf(String::isEmpty);
        set(slot, ItemBuilder.of(icon).name((enabled ? "<gold>" : "<dark_gray>") + name).lore(lines).build(), click -> {
            if (!enabled) {
                playError();
                Messages.send(viewer, "<red>게임 중에만 쓸 수 있습니다.");
                return;
            }
            playClick();
            handler.onClick(click);
        });
    }

    private RandomEventsModifier randomEvents() {
        for (Modifier modifier : game().modifiers().all()) {
            if (modifier instanceof RandomEventsModifier events) {
                return events;
            }
        }
        throw new IllegalStateException("랜덤 이벤트 규칙이 등록되지 않았습니다.");
    }

    /** alive=true면 생존 참가자, false면 탈락한 참가자(접속 중) */
    private List<Player> players(boolean alive) {
        List<Player> list = new ArrayList<>();
        for (Participant part : game().participants()) {
            Player player = Bukkit.getPlayer(part.id());
            if (player != null && part.alive() == alive) {
                list.add(player);
            }
        }
        return list;
    }

    /** 텔레포트: 좌클릭 = 대상에게, 우클릭 = 대상을 나에게 */
    static final class TeleportMenu extends Menu {

        TeleportMenu(MenuManager menus, Player viewer) {
            super(menus, viewer);
        }

        @Override
        protected String title() {
            return "<dark_gray>텔레포트";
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
            List<Player> targets = new ArrayList<>();
            for (Participant part : game().participants()) {
                Player player = Bukkit.getPlayer(part.id());
                if (player != null && part.alive()) {
                    targets.add(player);
                }
            }
            targets.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            if (targets.isEmpty()) {
                set(22, ItemBuilder.of(Material.BARRIER).name("<gray>생존 참가자가 없습니다.").build());
            }
            for (int i = 0; i < Math.min(45, targets.size()); i++) {
                Player target = targets.get(i);
                Location loc = target.getLocation();
                set(i, ItemBuilder.of(PlayerHeads.of(target)).name("<white>" + target.getName())
                                .lore("<gray>위치: " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ(),
                                        "<gray>체력: " + (int) Math.ceil(target.getHealth()), "",
                                        "<white>좌클릭</white>: 대상에게 이동", "<white>우클릭</white>: 내 위치로 데려오기").build(),
                        click -> {
                            if (click.isRightClick()) {
                                bring(target);
                            } else if (click.isLeftClick()) {
                                go(target);
                            }
                        });
            }
            backButton(45, () -> new InterventionMenu(menus, viewer));
        }

        private void go(Player target) {
            // 참가자가 아닌 관리자는 관전 모드로 들어가 게임에 영향을 주지 않게 합니다.
            Participant self = game().participant(viewer.getUniqueId());
            if ((self == null || !self.alive()) && viewer.getGameMode() != GameMode.SPECTATOR) {
                viewer.setGameMode(GameMode.SPECTATOR);
            }
            viewer.teleportAsync(target.getLocation());
            playClick();
            Messages.send(viewer, "<green><name>님에게 이동했습니다.", ph("name", target.getName()));
        }

        private void bring(Player target) {
            World world = game().worlds().current();
            if (world == null || !Worlds.same(viewer.getWorld(), world)) {
                playError();
                Messages.send(viewer, "<red>게임 월드 안에서만 데려올 수 있습니다.");
                return;
            }
            target.teleportAsync(viewer.getLocation());
            playClick();
            Messages.send(viewer, "<green><name>님을 데려왔습니다.", ph("name", target.getName()));
            Messages.send(target, "<yellow>관리자가 당신을 이동시켰습니다.");
        }
    }
}
