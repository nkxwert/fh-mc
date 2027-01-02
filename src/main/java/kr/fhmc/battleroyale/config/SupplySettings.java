package kr.fhmc.battleroyale.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Logger;

/**
 * 보급 상자 내용. supply.yml에 저장합니다.
 * 아이템 후보(pool) 중에서 picks개를 무작위로 골라 상자에 넣습니다.
 */
public final class SupplySettings {

    /** 후보 칸 수(편집 창 크기) */
    public static final int POOL_SIZE = 27;

    private final File file;
    private final Logger log;
    private final Runnable onChange;
    private final List<ItemStack> pool = new ArrayList<>();
    private int picks;

    SupplySettings(File file, Logger log, Runnable onChange) {
        this.file = file;
        this.log = log;
        this.onChange = onChange;
    }

    /** 후보 아이템(복사본) */
    public List<ItemStack> pool() {
        return pool.stream().map(ItemStack::clone).toList();
    }

    /** 상자 하나에 넣을 아이템 수 */
    public int picks() {
        return picks;
    }

    public void setPool(List<ItemStack> items) {
        pool.clear();
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty() && pool.size() < POOL_SIZE) {
                pool.add(item.clone());
            }
        }
        saveAndNotify();
    }

    public void setPicks(int value) {
        picks = Math.max(1, Math.min(POOL_SIZE, value));
        saveAndNotify();
    }

    void loadOrCopy(SupplySettings other) {
        if (file.exists()) { load(); return; }
        pool.clear();
        pool.addAll(other.pool());
        picks = other.picks();
        save();
    }

    void load() {
        pool.clear();
        if (!file.exists()) {
            picks = 6;
            pool.add(new ItemStack(Material.GOLDEN_APPLE, 2));
            pool.add(new ItemStack(Material.DIAMOND, 3));
            pool.add(new ItemStack(Material.IRON_INGOT, 10));
            pool.add(new ItemStack(Material.ENDER_PEARL, 2));
            pool.add(new ItemStack(Material.ARROW, 16));
            pool.add(new ItemStack(Material.BOW));
            pool.add(new ItemStack(Material.DIAMOND_SWORD));
            pool.add(new ItemStack(Material.IRON_CHESTPLATE));
            pool.add(new ItemStack(Material.COOKED_BEEF, 8));
            pool.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 16));
            save();
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        picks = Math.max(1, Math.min(POOL_SIZE, yaml.getInt("picks", 6)));
        for (String encoded : yaml.getStringList("pool")) {
            try {
                pool.add(ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded)));
            } catch (RuntimeException e) {
                log.warning("supply.yml 아이템 하나를 읽지 못해 건너뜁니다: " + e.getMessage());
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of(
                "보급 상자 내용 (관리자 GUI → 실시간 개입 → 보급 상자 내용 편집)",
                "pool의 아이템 중 picks개를 무작위로 골라 상자에 넣습니다.",
                "아이템 값은 직렬화된 데이터이므로 직접 고치지 마세요."));
        yaml.set("picks", picks);
        yaml.set("pool", pool.stream().map(i -> Base64.getEncoder().encodeToString(i.serializeAsBytes())).toList());
        try {
            yaml.save(file);
        } catch (IOException e) {
            log.severe("supply.yml 저장 실패: " + e.getMessage());
        }
    }

    private void saveAndNotify() {
        save();
        onChange.run();
    }
}
