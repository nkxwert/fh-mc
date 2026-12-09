package kr.fhmc.battleroyale.config;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * 광물 시간 시작 시 지급하는 기본 지급품.
 * 2단계에서 상자 GUI로 편집한 아이템을 그대로 저장하는 방식이 추가됩니다.
 */
public final class KitSettings {

    /** 포션 효과 하나. seconds가 0이면 광물 시간이 끝날 때까지 유지합니다. */
    public record KitEffect(PotionEffectType type, int amplifier, int seconds) {
    }

    private final int level;
    private final List<ItemStack> items;
    private final List<KitEffect> effects;

    public KitSettings(int level, List<ItemStack> items, List<KitEffect> effects) {
        this.level = level;
        this.items = List.copyOf(items);
        this.effects = List.copyOf(effects);
    }

    public int level() {
        return level;
    }

    public List<ItemStack> items() {
        return items;
    }

    public List<KitEffect> effects() {
        return effects;
    }

    /** 플레이어에게 지급품을 줍니다. prepSeconds는 "광물 시간 동안" 효과의 길이로 쓰입니다. */
    public void apply(Player player, int prepSeconds) {
        player.setLevel(level);
        for (ItemStack item : items) {
            player.getInventory().addItem(item.clone()).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
        for (KitEffect effect : effects) {
            int seconds = effect.seconds() > 0 ? effect.seconds() : prepSeconds;
            player.addPotionEffect(new PotionEffect(effect.type(), seconds * 20, effect.amplifier(), false, false, true));
        }
    }

    static KitSettings load(ConfigurationSection section, Logger log) {
        if (section == null) {
            return new KitSettings(0, List.of(), List.of());
        }
        List<ItemStack> items = new ArrayList<>();
        for (Map<?, ?> map : section.getMapList("items")) {
            String name = String.valueOf(map.get("material"));
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isItem()) {
                log.warning("지급품 아이템을 찾을 수 없습니다: " + name);
                continue;
            }
            int amount = map.get("amount") instanceof Number n ? n.intValue() : 1;
            items.add(new ItemStack(material, Math.max(1, amount)));
        }
        List<KitEffect> effects = new ArrayList<>();
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT);
        for (Map<?, ?> map : section.getMapList("effects")) {
            String name = String.valueOf(map.get("type")).toLowerCase();
            PotionEffectType type = registry.get(Key.key(name));
            if (type == null) {
                log.warning("포션 효과를 찾을 수 없습니다: " + name);
                continue;
            }
            int amplifier = map.get("amplifier") instanceof Number n ? n.intValue() : 0;
            int seconds = map.get("seconds") instanceof Number n ? n.intValue() : 0;
            effects.add(new KitEffect(type, Math.max(0, amplifier), Math.max(0, seconds)));
        }
        return new KitSettings(section.getInt("level", 0), items, effects);
    }
}
