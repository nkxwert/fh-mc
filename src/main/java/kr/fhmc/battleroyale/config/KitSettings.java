package kr.fhmc.battleroyale.config;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * 광물 시간 시작 시 지급하는 기본 지급품. kit.yml에 저장합니다.
 * <p>
 * 아이템은 플레이어 인벤토리 칸 번호 그대로 저장합니다.
 * 0~8 핫바, 9~35 인벤토리, 36 신발, 37 바지, 38 상의, 39 투구, 40 왼손.
 * 인첸트·이름 등이 그대로 보존되도록 Paper 공식 직렬화(버전이 올라가도 자동 변환됨)를 씁니다.
 */
public final class KitSettings {

    /** 포션 효과 하나. seconds가 0이면 광물 시간이 끝날 때까지 유지합니다. */
    public record KitEffect(PotionEffectType type, int amplifier, int seconds) {
    }

    /** 인벤토리 칸 수(0~40) */
    public static final int SLOT_COUNT = 41;

    private final File file;
    private final Logger log;
    private final Runnable onChange;

    private int level;
    private final Map<Integer, ItemStack> items = new TreeMap<>();
    private List<KitEffect> effects = new ArrayList<>();

    KitSettings(File file, Logger log, Runnable onChange) {
        this.file = file;
        this.log = log;
        this.onChange = onChange;
    }

    // ───────────────────────── 조회 ─────────────────────────

    public int level() {
        return level;
    }

    /** 칸 번호 → 아이템(복사본) */
    public Map<Integer, ItemStack> items() {
        Map<Integer, ItemStack> copy = new TreeMap<>();
        items.forEach((slot, item) -> copy.put(slot, item.clone()));
        return copy;
    }

    public List<KitEffect> effects() {
        return List.copyOf(effects);
    }

    // ───────────────────────── 변경(즉시 저장) ─────────────────────────

    public void setLevel(int level) {
        this.level = Math.max(0, level);
        saveAndNotify();
    }

    public void setItems(Map<Integer, ItemStack> newItems) {
        items.clear();
        newItems.forEach((slot, item) -> {
            if (slot >= 0 && slot < SLOT_COUNT && item != null && !item.isEmpty()) {
                items.put(slot, item.clone());
            }
        });
        saveAndNotify();
    }

    public void setEffects(List<KitEffect> newEffects) {
        this.effects = new ArrayList<>(newEffects);
        saveAndNotify();
    }

    /**
     * 플레이어에게 지급품을 줍니다.
     * @param prepSeconds 남은 광물 시간. "광물 시간 동안" 효과의 길이이며, 0 이하(킬타임 중 부활 등)면 그 효과는 주지 않습니다.
     */
    public void apply(Player player, int prepSeconds) {
        apply(player, prepSeconds, false);
    }

    public void apply(Player player, int prepSeconds, boolean blockOffhand) {
        player.setLevel(level);
        PlayerInventory inventory = player.getInventory();
        items.forEach((slot, item) -> {
            ItemStack current = inventory.getItem(slot);
            if (!(blockOffhand && slot == 40) && (current == null || current.isEmpty())) {
                inventory.setItem(slot, item.clone());
            } else {
                inventory.addItem(item.clone()).values()
                        .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            }
        });
        applyEffects(player, prepSeconds);
    }

    public void applyEffects(Player player, int prepSeconds) {
        for (KitEffect effect : effects) {
            int seconds = effect.seconds() > 0 ? effect.seconds() : prepSeconds;
            if (seconds <= 0) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(effect.type(), seconds * 20, effect.amplifier(), false, false, true));
        }
    }

    /** "광물 시간 동안" 효과를 없앱니다(광물 시간이 끝나거나 건너뛰었을 때). 특수 규칙의 무한 효과는 건드리지 않습니다. */
    public void removePrepEffects(Player player) {
        for (KitEffect effect : effects) {
            if (effect.seconds() != 0) {
                continue;
            }
            PotionEffect current = player.getPotionEffect(effect.type());
            if (current != null && !current.isInfinite() && current.getAmplifier() == effect.amplifier()) {
                player.removePotionEffect(effect.type());
            }
        }
    }

    // ───────────────────────── 파일 입출력 ─────────────────────────

    /**
     * kit.yml을 읽습니다. 파일이 없으면 1단계 형식(config.yml의 kit 항목)을 옮겨 오거나 기본값을 만듭니다.
     *
     * @return 1단계 형식에서 옮겨 왔으면 true(호출한 쪽에서 config.yml의 kit 항목을 지웁니다)
     */
    boolean load(ConfigurationSection legacy) {
        items.clear();
        effects = new ArrayList<>();
        if (file.exists()) {
            readFile();
            return false;
        }
        boolean migrated = false;
        if (legacy != null) {
            readLegacy(legacy);
            log.info("config.yml의 kit 설정을 kit.yml로 옮겼습니다.");
            migrated = true;
        } else {
            loadDefaults();
        }
        save();
        return migrated;
    }

    void loadOrCopy(KitSettings source) {
        if (file.exists()) {
            load(null);
            return;
        }
        copyFrom(source);
        save();
    }

    private void copyFrom(KitSettings source) {
        level = source.level;
        items.clear();
        items.putAll(source.items());
        effects = new ArrayList<>(source.effects);
    }

    public KitSettings snapshot() {
        KitSettings copy = new KitSettings(file, log, () -> {});
        copy.copyFrom(this);
        return copy;
    }

    private void readFile() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        level = Math.max(0, yaml.getInt("level", 0));
        ConfigurationSection itemSection = yaml.getConfigurationSection("items");
        if (itemSection != null) {
            for (String key : itemSection.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(key);
                    byte[] bytes = Base64.getDecoder().decode(itemSection.getString(key, ""));
                    if (slot >= 0 && slot < SLOT_COUNT) {
                        items.put(slot, ItemStack.deserializeBytes(bytes));
                    }
                } catch (RuntimeException e) {
                    log.warning(file.getName() + "의 " + key + "번 칸 아이템을 읽지 못해 건너뜁니다: " + e.getMessage());
                }
            }
        }
        effects = readEffects(yaml.getMapList("effects"));
    }

    private void readLegacy(ConfigurationSection legacy) {
        level = Math.max(0, legacy.getInt("level", 0));
        int slot = 0;
        for (Map<?, ?> map : legacy.getMapList("items")) {
            Material material = Material.matchMaterial(String.valueOf(map.get("material")));
            if (material == null || !material.isItem() || slot >= 36) {
                continue;
            }
            int amount = map.get("amount") instanceof Number n ? n.intValue() : 1;
            items.put(slot++, new ItemStack(material, Math.max(1, amount)));
        }
        effects = readEffects(legacy.getMapList("effects"));
    }

    private void loadDefaults() {
        level = 30;
        items.put(0, new ItemStack(Material.ENCHANTING_TABLE));
        items.put(1, new ItemStack(Material.BOOKSHELF, 15));
        items.put(2, new ItemStack(Material.LAPIS_LAZULI, 32));
        items.put(8, new ItemStack(Material.COOKED_BEEF, 16));
        PotionEffectType haste = effectType("haste");
        if (haste != null) {
            effects.add(new KitEffect(haste, 1, 0));
        }
    }

    private List<KitEffect> readEffects(List<Map<?, ?>> list) {
        List<KitEffect> result = new ArrayList<>();
        for (Map<?, ?> map : list) {
            PotionEffectType type = effectType(String.valueOf(map.get("type")));
            if (type == null) {
                log.warning("포션 효과를 찾을 수 없습니다: " + map.get("type"));
                continue;
            }
            int amplifier = map.get("amplifier") instanceof Number n ? n.intValue() : 0;
            int seconds = map.get("seconds") instanceof Number n ? n.intValue() : 0;
            result.add(new KitEffect(type, Math.max(0, amplifier), Math.max(0, seconds)));
        }
        return result;
    }

    private static PotionEffectType effectType(String name) {
        try {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).get(Key.key(name.toLowerCase()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of(
                "기본 지급품 (관리자 GUI → 지급품 편집에서 바꾸면 자동 저장됩니다)",
                "items의 칸 번호: 0~8 핫바, 9~35 인벤토리, 36 신발, 37 바지, 38 상의, 39 투구, 40 왼손",
                "아이템 값은 직렬화된 데이터이므로 직접 고치지 마세요."));
        yaml.set("level", level);
        List<Map<String, Object>> effectList = new ArrayList<>();
        for (KitEffect e : effects) {
            effectList.add(Map.of("type", e.type().key().asString(), "amplifier", e.amplifier(), "seconds", e.seconds()));
        }
        yaml.set("effects", effectList);
        items.forEach((slot, item) ->
                yaml.set("items." + slot, Base64.getEncoder().encodeToString(item.serializeAsBytes())));
        try {
            yaml.save(file);
        } catch (IOException e) {
            log.severe(file.getName() + " 저장 실패: " + e.getMessage());
        }
    }

    private void saveAndNotify() {
        save();
        onChange.run();
    }
}
