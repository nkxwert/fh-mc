package kr.fhmc.battleroyale.modifier;

import org.bukkit.GameRules;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.List;

/** 낙하 데미지 없음 */
public final class NoFallModifier extends Modifier {

    @Override
    public String id() {
        return "no_fall";
    }

    @Override
    public String displayName() {
        return "낙하 데미지 없음";
    }

    @Override
    public Material icon() {
        return Material.FEATHER;
    }

    @Override
    public List<String> description() {
        return List.of("떨어져도 피해를 받지 않습니다.");
    }

    @Override
    public void onStart(World world) {
        world.setGameRule(GameRules.FALL_DAMAGE, false);
    }
}
