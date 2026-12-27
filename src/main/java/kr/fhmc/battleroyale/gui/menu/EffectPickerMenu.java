package kr.fhmc.battleroyale.gui.menu;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import kr.fhmc.battleroyale.config.KitSettings.KitEffect;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 추가할 포션 효과 고르기(페이지 단위) */
public final class EffectPickerMenu extends Menu {

    private static final int PER_PAGE = 45;

    private final int page;

    private final boolean soup;

    public EffectPickerMenu(MenuManager menus, Player viewer, boolean soup, int page) {
        super(menus, viewer);
        this.soup = soup;
        this.page = page;
    }

    @Override
    protected String title() {
        return "<dark_gray>" + (soup ? "Soup PvP · " : "배틀로얄 · ") + "효과 추가 (" + (page + 1) + "쪽)";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        List<PotionEffectType> all = new ArrayList<>();
        RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).forEach(all::add);
        all.sort(Comparator.comparing(t -> t.key().asString()));
        List<PotionEffectType> owned = settings().kit(soup).effects().stream().map(KitEffect::type).toList();
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);

        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= all.size()) {
                break;
            }
            PotionEffectType type = all.get(index);
            boolean has = owned.contains(type);
            set(i, ItemBuilder.of(KitEffectMenu.potionIcon(type)).name(KitEffectMenu.effectName(type))
                    .lore(has ? "<dark_gray>이미 추가된 효과입니다." : "<white>클릭</white>: 추가")
                    .glow(has).build(), click -> {
                if (owned.contains(type)) {
                    playError();
                    return;
                }
                List<KitEffect> list = new ArrayList<>(settings().kit(soup).effects());
                list.add(new KitEffect(type, 0, 0));
                settings().kit(soup).setEffects(list);
                playClick();
                Messages.send(viewer, "<green>효과를 추가했습니다. 세기와 시간을 조정하세요.");
                menus.open(new KitEffectMenu(menus, viewer, soup));
            });
        }
        if (page > 0) {
            set(48, ItemBuilder.of(Material.ARROW).name("<yellow>이전 쪽").build(),
                    click -> menus.open(new EffectPickerMenu(menus, viewer, soup, page - 1)));
        }
        set(49, ItemBuilder.of(Material.PAPER).name("<gray>" + (page + 1) + " / " + pages + "쪽").build());
        if (page + 1 < pages) {
            set(50, ItemBuilder.of(Material.ARROW).name("<yellow>다음 쪽").build(),
                    click -> menus.open(new EffectPickerMenu(menus, viewer, soup, page + 1)));
        }
        backButton(45, () -> new KitEffectMenu(menus, viewer, soup));
    }
}
