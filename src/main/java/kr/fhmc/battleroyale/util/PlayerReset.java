package kr.fhmc.battleroyale.util;

import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

/** 플레이어 상태(인벤토리, 체력, 경험치 등)를 초기화합니다. */
public final class PlayerReset {

    /** 플레이어 기본 공격 속도(바닐라) */
    public static final double VANILLA_ATTACK_SPEED = 4.0;

    private PlayerReset() {
    }

    public static void reset(Player player, GameMode mode) {
        reset(player, mode, false);
    }

    public static void reset(Player player, GameMode mode, boolean keepInventory) {
        player.setGameMode(mode);
        if (!keepInventory) {
            player.getInventory().clear();
            player.getEnderChest().clear();
            player.setItemOnCursor(null);
            player.setLevel(0);
            player.setExp(0f);
        }
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(maxHealth != null ? maxHealth.getValue() : 20.0);
        AttributeInstance attackSpeed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (attackSpeed != null) {
            attackSpeed.setBaseValue(VANILLA_ATTACK_SPEED);
        }
        player.setFoodLevel(20);
        player.setSaturation(5f);
        player.setExhaustion(0f);
        player.setFireTicks(0);
        player.setFallDistance(0f);
        player.setFreezeTicks(0);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
    }
}
