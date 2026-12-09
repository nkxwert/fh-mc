package kr.fhmc.battleroyale.game;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

/** 사망 원인을 한국어로 표현합니다. */
final class DeathCauses {

    private DeathCauses() {
    }

    static String korean(Player player) {
        EntityDamageEvent last = player.getLastDamageCause();
        if (last == null) {
            return "사망";
        }
        return switch (last.getCause()) {
            case FALL -> "낙사";
            case LAVA -> "용암";
            case FIRE, FIRE_TICK, HOT_FLOOR, CAMPFIRE -> "불에 탐";
            case DROWNING -> "익사";
            case VOID -> "공허로 추락";
            case WORLD_BORDER -> "자기장";
            case SUFFOCATION -> "질식";
            case STARVATION -> "굶주림";
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> "폭발";
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK -> "몬스터에게 당함";
            case PROJECTILE -> "투사체에 맞음";
            case POISON, MAGIC, WITHER -> "효과로 인한 피해";
            case FREEZE -> "동사";
            case LIGHTNING -> "번개";
            case CONTACT -> "가시에 찔림";
            case KILL, SUICIDE -> "처치됨";
            default -> "사망";
        };
    }
}
