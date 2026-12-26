package kr.fhmc.battleroyale.gui;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.gui.menu.MainMenu;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Permissions;
import kr.fhmc.battleroyale.preset.PresetManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * 메뉴 열기, 1초 갱신, 설정 변경 시 다시 그리기, 채팅 입력, 지급품 편집 잠금을 관리합니다.
 */
public final class MenuManager {

    private final Plugin plugin;
    private final GameManager game;
    private final GameSettings settings;
    private final ChatInput chatInput;
    private boolean refreshQueued;
    private UUID kitEditor;

    public MenuManager(Plugin plugin, GameManager game, GameSettings settings) {
        this.plugin = plugin;
        this.game = game;
        this.settings = settings;
        this.chatInput = new ChatInput(plugin, this);
        settings.addChangeListener(this::queueRefresh);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickLive, 20L, 20L);
    }

    public ChatInput chatInput() {
        return chatInput;
    }

    public GameManager game() {
        return game;
    }

    public GameSettings settings() {
        return settings;
    }

    private PresetManager presets;

    public PresetManager presets() {
        return presets;
    }

    public void setPresets(PresetManager presets) {
        this.presets = presets;
    }

    /** 다음 틱에 메뉴를 엽니다(클릭 이벤트 도중 창을 바꾸면 문제가 생기므로). */
    public void open(Menu menu) {
        runNextTick(() -> {
            if (menu.viewer().isOnline()) {
                menu.openNow();
            }
        });
    }

    /** 관리자 메인 메뉴 */
    public void openMain(Player player) {
        if (!Permissions.isAdmin(player)) {
            Messages.send(player, "<red>권한이 없습니다.");
            return;
        }
        open(new MainMenu(this, player));
    }

    void runNextTick(Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    /** 채팅 입력을 받습니다. handler는 오류 메시지(성공이면 null)를 돌려줍니다. 끝나면 reopen을 다시 엽니다. */
    public void input(Player player, String prompt, Function<String, String> handler, Menu reopen) {
        chatInput.request(player, prompt, handler, reopen);
    }

    // ───────────────────────── 갱신 ─────────────────────────

    private void queueRefresh() {
        if (refreshQueued || !plugin.isEnabled()) {
            return;
        }
        refreshQueued = true;
        runNextTick(() -> {
            refreshQueued = false;
            for (Menu menu : openMenus()) {
                if (!menu.hasEditableSlots()) {
                    menu.render();
                }
            }
        });
    }

    private void tickLive() {
        for (Menu menu : openMenus()) {
            if (menu.liveRefresh()) {
                menu.refreshLive();
            }
        }
    }

    private List<Menu> openMenus() {
        List<Menu> result = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            var top = player.getOpenInventory().getTopInventory();
            if (top == null) continue;
            InventoryHolder holder = top.getHolder(false);
            if (holder instanceof Menu menu) {
                result.add(menu);
            }
        }
        return result;
    }

    /** 플러그인 종료 시 열린 메뉴를 모두 닫습니다(편집 중인 지급품은 닫힐 때 저장됨). */
    public void closeAll() {
        for (Menu menu : openMenus()) {
            menu.viewer().closeInventory();
        }
    }

    // ───────────────────────── 지급품 편집 잠금 ─────────────────────────

    /** 지급품 편집 권한을 얻습니다. 다른 사람이 편집 중이면 false. */
    public boolean lockKitEditor(Player player) {
        if (kitEditor != null && !kitEditor.equals(player.getUniqueId())) {
            Player other = Bukkit.getPlayer(kitEditor);
            if (other != null && other.isOnline()) {
                return false;
            }
        }
        kitEditor = player.getUniqueId();
        return true;
    }

    public void unlockKitEditor(Player player) {
        if (player.getUniqueId().equals(kitEditor)) {
            kitEditor = null;
        }
    }

    /** 지급품·보급 상자 편집 창이 열려 있는지 */
    public boolean isItemEditorBusy() {
        if (kitEditor == null) {
            return false;
        }
        Player editor = Bukkit.getPlayer(kitEditor);
        return editor != null && editor.isOnline();
    }

    public String kitEditorName() {
        Player other = kitEditor == null ? null : Bukkit.getPlayer(kitEditor);
        return other == null ? "?" : other.getName();
    }
}
