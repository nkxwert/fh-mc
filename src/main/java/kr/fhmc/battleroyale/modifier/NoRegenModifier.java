package kr.fhmc.battleroyale.modifier;

import org.bukkit.GameRules;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.List;

/** 자연 회복 없음(UHC): 배고픔으로 체력이 차지 않습니다. */
public final class NoRegenModifier extends Modifier {

    @Override
    public String id() {
        return "no_regen";
    }

    @Override
    public String displayName() {
        return "자연 회복 없음(UHC)";
    }

    @Override
    public Material icon() {
        return Material.GOLDEN_APPLE;
    }

    @Override
    public List<String> description() {
        return List.of("배가 불러도 체력이 저절로 차지 않습니다.", "황금 사과·포션으로만 회복할 수 있습니다.");
    }

    @Override
    public void onStart(World world) {
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
    }
}
