package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.gui.ChatInput;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.modifier.Modifier;
import kr.fhmc.battleroyale.preset.PresetManager;
import kr.fhmc.battleroyale.preset.PresetNames;
import kr.fhmc.battleroyale.preset.PresetStore;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 8. 프리셋: 현재 설정 전체를 이름 붙여 저장하고 불러옵니다. */
public final class PresetMenu extends Menu {

    private static final int PER_PAGE = 36;
    private int page;

    public PresetMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
    }

    private PresetManager presets() {
        return menus.presets();
    }

    @Override
    protected String title() {
        return "<dark_gray>프리셋";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        List<PresetStore.Preset> list = presets().list();
        set(4, ItemBuilder.of(Material.WRITABLE_BOOK).name("<gold>프리셋")
                .lore("진행 · 맵 · 팀 · 특수 규칙 · 지급품 · 보급 상자", "설정 전체를 이름 붙여 저장하고 불러옵니다.",
                        "<dark_gray>로비 위치, 순위판, 전적 설정은 담지 않습니다.", "",
                        "저장된 프리셋: <white>" + list.size() + "개").build());

        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= list.size()) {
                break;
            }
            PresetStore.Preset preset = list.get(index);
            List<String> lore = new ArrayList<>(PresetManager.summary(preset, this::modifierName));
            if (preset.savedAt() > 0) {
                lore.add("<dark_gray>저장: " + StatsMenu.DATE.format(Instant.ofEpochMilli(preset.savedAt())));
            }
            lore.add("");
            lore.add("<white>좌클릭</white>: 불러오기");
            lore.add("<white>우클릭</white>: 현재 설정으로 덮어쓰기");
            lore.add("<white>Shift+우클릭</white>: 삭제");
            lore.addAll(nextGameNote());
            set(9 + i, ItemBuilder.of(preset.hasKit() ? Material.ENCHANTED_BOOK : Material.BOOK)
                    .name("<yellow>" + Messages.plainSafe(preset.name())).lore(lore).build(), click -> onPreset(preset.name(), click));
        }
        if (list.isEmpty()) {
            set(31, ItemBuilder.of(Material.BARRIER).name("<gray>저장된 프리셋이 없습니다.").build());
        }

        set(49, ItemBuilder.of(Material.LIME_DYE).name("<green><bold>현재 설정 저장")
                .lore("지금 설정을 새 프리셋으로 저장합니다.", "이름은 채팅으로 입력합니다(" + PresetNames.MAX_LENGTH + "자 이하).", "",
                        "<white>클릭</white>: 이름 입력").build(), click -> askName());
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
        backButton(45, () -> new MainMenu(menus, viewer));
    }

    private void onPreset(String name, ClickType click) {
        if (click == ClickType.SHIFT_RIGHT) {
            playClick();
            menus.open(new ConfirmMenu(menus, viewer, "'" + name + "' 프리셋을 삭제할까요?", () -> {
                presets().delete(name);
                Messages.send(viewer, "<yellow>'<name>' 프리셋을 삭제했습니다.", ph("name", name));
            }, () -> new PresetMenu(menus, viewer)));
        } else if (click.isRightClick()) {
            playClick();
            menus.open(new ConfirmMenu(menus, viewer, "'" + name + "'을(를) 현재 설정으로 덮어쓸까요?",
                    () -> save(name), () -> new PresetMenu(menus, viewer)));
        } else if (click.isLeftClick()) {
            playClick();
            menus.open(new ConfirmMenu(menus, viewer, "'" + name + "' 프리셋을 불러올까요? (현재 설정이 바뀝니다)",
                    () -> load(name), () -> new PresetMenu(menus, viewer)));
        }
    }

    private void askName() {
        playClick();
        menus.input(viewer, "<gold>새 프리셋 이름</gold>을 입력하세요. <gray>(한글·영문·숫자, " + PresetNames.MAX_LENGTH + "자 이하)", text -> {
            String name;
            try {
                name = PresetNames.normalize(text);
            } catch (IllegalArgumentException e) {
                return e.getMessage();
            }
            if (presets().exists(name)) {
                // 같은 이름이 있으면 덮어쓸지 물어봅니다.
                menus.open(new ConfirmMenu(menus, viewer, "'" + name + "'이(가) 이미 있습니다. 덮어쓸까요?",
                        () -> save(name), () -> new PresetMenu(menus, viewer)));
                return ChatInput.HANDLED;
            }
            save(name);
            menus.open(new PresetMenu(menus, viewer));
            return ChatInput.HANDLED;
        }, this);
    }

    private void save(String name) {
        try {
            presets().save(name);
            Messages.send(viewer, "<green>'<name>' 프리셋으로 저장했습니다.", ph("name", name));
        } catch (Exception e) {
            playError();
            Messages.send(viewer, "<red>저장하지 못했습니다: <msg>", ph("msg", String.valueOf(e.getMessage())));
        }
    }

    private void load(String name) {
        try {
            presets().load(name);
            Messages.send(viewer, "<green>'<name>' 프리셋을 불러왔습니다.", ph("name", name));
            if (game().state().isRunning() || game().isLoading()) {
                Messages.send(viewer, "<gold>진행 중인 판에는 적용되지 않고 다음 판부터 적용됩니다.");
            }
        } catch (Exception e) {
            playError();
            Messages.send(viewer, "<red><msg>", ph("msg", String.valueOf(e.getMessage())));
        }
    }

    private String modifierName(String id) {
        for (Modifier m : game().modifiers().all()) {
            if (m.id().equals(id)) {
                return m.displayName();
            }
        }
        return id;
    }
}
