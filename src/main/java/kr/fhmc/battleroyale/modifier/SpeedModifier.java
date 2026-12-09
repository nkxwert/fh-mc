package kr.fhmc.battleroyale.modifier;

import kr.fhmc.battleroyale.game.Participant;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 신속 모드: 참가자 전원이 게임 내내 신속 II 효과를 받습니다(우유를 마셔도 다시 걸림). */
public final class SpeedModifier extends Modifier {

    @Override
    public String id() {
        return "speed";
    }

    @Override
    public String displayName() {
        return "신속 모드";
    }

    @Override
    public Material icon() {
        return Material.SUGAR;
    }

    @Override
    public List<String> description() {
        return List.of("참가자 전원에게 게임 내내 신속 II 효과가 걸립니다.");
    }

    @Override
    public void applyTo(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false, true));
    }

    @Override
    public void onSecond() {
        for (Participant participant : game.participants()) {
            if (!participant.alive()) {
                continue;
            }
            Player player = Bukkit.getPlayer(participant.id());
            if (player != null && isGameWorld(player.getWorld()) && !player.hasPotionEffect(PotionEffectType.SPEED)) {
                applyTo(player);
            }
        }
    }
}
