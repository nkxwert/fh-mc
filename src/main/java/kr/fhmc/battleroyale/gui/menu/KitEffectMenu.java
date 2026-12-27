package kr.fhmc.battleroyale.gui.menu;

import kr.fhmc.battleroyale.config.KitSettings;
import kr.fhmc.battleroyale.config.KitSettings.KitEffect;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.TimeInput;
import kr.fhmc.battleroyale.util.TimeFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.UnaryOperator;

/** 지급품 포션 효과 목록: 세기·시간 조정, 삭제, 추가 */
public final class KitEffectMenu extends Menu {

    static final int MAX_AMPLIFIER = 9;
    static final int MAX_SECONDS = 3600;

    private final boolean soup;

    public KitEffectMenu(MenuManager menus, Player viewer, boolean soup) {
        super(menus, viewer);
        this.soup = soup;
    }

    @Override
    protected String title() {
        return "<dark_gray>" + (soup ? "Soup PvP · " : "배틀로얄 · ") + "지급품 포션 효과";
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        KitSettings kit = settings().kit(soup);
        List<KitEffect> effects = kit.effects();
        set(4, ItemBuilder.of(Material.BREWING_STAND).name("<gold>포션 효과")
                .lore("광물 시간이 시작될 때 적용됩니다.", "지속 시간이 0이면 광물 시간 동안 유지됩니다.").build());

        int[] slots = BorderPhaseListMenu.SLOTS;
        for (int i = 0; i < effects.size() && i < slots.length; i++) {
            KitEffect effect = effects.get(i);
            int index = i;
            ItemStack icon = ItemBuilder.of(potionIcon(effect.type()))
                    .name(effectName(effect.type()).append(Component.text(" " + (effect.amplifier() + 1) + "단계", NamedTextColor.YELLOW)))
                    .lore("세기: <white>" + (effect.amplifier() + 1) + "단계",
                            "지속: <white>" + (effect.seconds() == 0 ? "광물 시간 동안" : TimeFormat.korean(effect.seconds())),
                            "",
                            "<white>좌/우클릭</white>: 세기 +1 / -1",
                            "<white>Shift</white>+좌/우클릭: 지속 시간 +30초 / -30초",
                            "<white><key:key.drop></white> 또는 <white>숫자키</white>: 지속 시간 직접 입력 <dark_gray>(0 = 광물 시간 동안)",
                            "<white>Ctrl+<key:key.drop></white>: 삭제")
                    .lore(nextGameNote())
                    .build();
            set(slots[i], icon, click -> {
                switch (click) {
                    case LEFT -> update(index, e -> new KitEffect(e.type(), Math.min(MAX_AMPLIFIER, e.amplifier() + 1), e.seconds()));
                    case RIGHT -> update(index, e -> new KitEffect(e.type(), Math.max(0, e.amplifier() - 1), e.seconds()));
                    case SHIFT_LEFT -> update(index, e -> new KitEffect(e.type(), e.amplifier(), Math.min(MAX_SECONDS, e.seconds() + 30)));
                    case SHIFT_RIGHT -> update(index, e -> new KitEffect(e.type(), e.amplifier(), Math.max(0, e.seconds() - 30)));
                    case DROP, NUMBER_KEY -> menus.input(viewer, "<gold>지속 시간</gold>을 입력하세요. <gray>0이면 광물 시간 동안, 최대 1시간", text -> {
                        OptionalInt seconds = TimeInput.parse(text);
                        if (seconds.isEmpty() || seconds.getAsInt() > MAX_SECONDS) {
                            return "0 ~ 3600초 사이로 입력해 주세요. 예: 0, 5분, 90";
                        }
                        update(index, e -> new KitEffect(e.type(), e.amplifier(), seconds.getAsInt()));
                        return null;
                    }, this);
                    case CONTROL_DROP -> {
                        List<KitEffect> list = new ArrayList<>(settings().kit(soup).effects());
                        if (index < list.size()) {
                            list.remove(index);
                            settings().kit(soup).setEffects(list);
                        }
                    }
                    default -> {
                        return;
                    }
                }
                playClick();
            });
        }

        if (effects.size() < slots.length) {
            set(49, ItemBuilder.of(Material.LIME_DYE).name("<green>효과 추가").lore("목록에서 효과를 고릅니다.").build(), click -> {
                playClick();
                menus.open(new EffectPickerMenu(menus, viewer, soup, 0));
            });
        }
        backButton(45, () -> new KitMenu(menus, viewer, soup));
    }

    private void update(int index, UnaryOperator<KitEffect> change) {
        List<KitEffect> list = new ArrayList<>(settings().kit(soup).effects());
        if (index < list.size()) {
            list.set(index, change.apply(list.get(index)));
            settings().kit(soup).setEffects(list);
        }
    }

    /** 효과 색으로 물든 물약 아이콘 */
    static ItemStack potionIcon(PotionEffectType type) {
        ItemStack potion = new ItemStack(Material.POTION);
        potion.editMeta(PotionMeta.class, meta -> meta.setColor(type.getColor()));
        return potion;
    }

    /** 효과 이름(클라이언트 언어로 번역되어 보임) */
    static Component effectName(PotionEffectType type) {
        return Component.translatable(type.translationKey(), NamedTextColor.GOLD);
    }
}
