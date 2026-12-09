package kr.fhmc.battleroyale.modifier;

import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 랜덤 이벤트: 킬타임 동안 일정 간격(±25%)으로 무작위 이벤트가 일어납니다.
 * - 보급 상자 낙하
 * - 위치 노출(생존자 전원 발광 15초)
 * - 축복(생존자 전원 재생 I 10초 + 포만감)
 */
public final class RandomEventsModifier extends Modifier {

    private final Random random = new Random();
    private int countdown = -1;

    @Override
    public String id() {
        return "random_events";
    }

    @Override
    public String displayName() {
        return "랜덤 이벤트";
    }

    @Override
    public Material icon() {
        return Material.FIREWORK_STAR;
    }

    @Override
    public List<String> description() {
        return List.of("킬타임 동안 무작위 이벤트가 일어납니다.",
                "보급 상자 낙하 · 위치 노출 · 축복",
                "<dark_gray>평균 간격은 아래 '랜덤 이벤트 간격'에서 설정");
    }

    @Override
    public void onKillStart(World world) {
        countdown = nextDelay();
    }

    @Override
    public void onEnd() {
        countdown = -1;
    }

    @Override
    public void onSecond() {
        if (game.state() != GameState.KILL || countdown < 0) {
            return;
        }
        if (--countdown <= 0) {
            trigger(random.nextInt(3));
            countdown = nextDelay();
        }
    }

    private int nextDelay() {
        int base = game.round().randomEventSeconds();
        return (int) Math.max(20, Math.round(base * (0.75 + random.nextDouble() * 0.5)));
    }

    /** 이벤트 실행(실시간 개입 메뉴에서도 호출) */
    public void trigger(int type) {
        List<Player> alive = new ArrayList<>();
        for (Participant participant : game.participants()) {
            Player player = Bukkit.getPlayer(participant.id());
            if (participant.alive() && player != null) {
                alive.add(player);
            }
        }
        switch (type) {
            case 0 -> {
                Messages.broadcast("<light_purple>[랜덤 이벤트]</light_purple> 보급 상자가 떨어집니다!");
                game.supply().dropRandom();
            }
            case 1 -> {
                Messages.broadcast("<light_purple>[랜덤 이벤트]</light_purple> <yellow>15초 동안 모든 생존자의 위치가 드러납니다!");
                alive.forEach(p -> p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 15 * 20, 0, false, false)));
            }
            default -> {
                Messages.broadcast("<light_purple>[랜덤 이벤트]</light_purple> <green>축복! 생존자 전원이 회복합니다.");
                alive.forEach(p -> {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 10 * 20, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, 20, 0));
                });
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f);
        }
    }
}
