package kr.fhmc.battleroyale.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.mm;

/** 메뉴 아이콘을 간단히 만드는 도우미. 이름·설명은 MiniMessage 형식입니다. */
public final class ItemBuilder {

    private final ItemStack item;
    private Component name;
    private final List<Component> lore = new ArrayList<>();
    private boolean glow;

    private ItemBuilder(ItemStack item) {
        this.item = item;
    }

    public static ItemBuilder of(Material material) {
        return new ItemBuilder(new ItemStack(material));
    }

    public static ItemBuilder of(ItemStack base) {
        return new ItemBuilder(base.clone());
    }

    public ItemBuilder name(String miniMessage) {
        this.name = mm("<!italic><white>" + miniMessage);
        return this;
    }

    public ItemBuilder name(Component component) {
        this.name = component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
        return this;
    }

    /** 설명 줄 추가(기본 회색) */
    public ItemBuilder lore(String... lines) {
        for (String line : lines) {
            lore.add(mm("<!italic><gray>" + line));
        }
        return this;
    }

    public ItemBuilder lore(Collection<String> lines) {
        lines.forEach(this::lore);
        return this;
    }

    public ItemBuilder amount(int amount) {
        item.setAmount(Math.max(1, Math.min(item.getMaxStackSize(), amount)));
        return this;
    }

    /** 반짝이는 효과(선택된 항목 표시용) */
    public ItemBuilder glow(boolean glow) {
        this.glow = glow;
        return this;
    }

    public ItemStack build() {
        item.editMeta(meta -> {
            if (name != null) {
                meta.displayName(name);
            }
            if (!lore.isEmpty()) {
                meta.lore(lore);
            }
            if (glow) {
                meta.setEnchantmentGlintOverride(true);
            }
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }
}
