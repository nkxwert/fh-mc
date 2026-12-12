package kr.fhmc.battleroyale.modifier;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 특수 규칙 등록부와 판 단위 활성화 관리 */
public final class ModifierManager {

    private final Plugin plugin;
    private final GameManager game;
    private final Map<String, Modifier> registry = new LinkedHashMap<>();
    private final List<Modifier> active = new ArrayList<>();

    public ModifierManager(Plugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
        // ── 새 규칙은 여기에 한 줄 추가 ──
        register(new AutoSmeltModifier());
        register(new DoubleOresModifier());
        register(new NoRegenModifier());
        register(new GoldenHeadModifier());
        register(new NoFallModifier());
        register(new SpeedModifier());
        register(new SpearSwapModifier());
        register(new RandomEventsModifier());
    }

    public void register(Modifier modifier) {
        modifier.bind(game, plugin);
        registry.put(modifier.id(), modifier);
    }

    /** 등록된 모든 규칙(메뉴 표시 순서) */
    public Collection<Modifier> all() {
        return registry.values();
    }

    public List<Modifier> active() {
        return List.copyOf(active);
    }

    /** 판 시작: 켜진 규칙을 등록하고 시작 처리를 합니다. */
    public void activate(Set<String> ids, World world) {
        deactivate();
        for (Modifier modifier : registry.values()) {
            if (ids.contains(modifier.id())) {
                active.add(modifier);
                plugin.getServer().getPluginManager().registerEvents(modifier, plugin);
                modifier.onStart(world);
            }
        }
        if (!active.isEmpty()) {
            Messages.broadcast("<light_purple>적용된 특수 규칙:</light_purple> <white><list>",
                    ph("list", String.join(", ", active.stream().map(Modifier::displayName).toList())));
        }
    }

    /** 판 종료: 모든 규칙 해제 */
    public void deactivate() {
        for (Modifier modifier : active) {
            HandlerList.unregisterAll(modifier);
            try {
                modifier.onEnd();
            } catch (RuntimeException e) {
                plugin.getLogger().warning("특수 규칙 종료 처리 오류(" + modifier.id() + "): " + e);
            }
        }
        active.clear();
    }

    public void onKillStart(World world) {
        active.forEach(m -> m.onKillStart(world));
    }

    public void onSecond() {
        for (Modifier modifier : List.copyOf(active)) {
            modifier.onSecond();
        }
    }

    public void applyTo(Player player) {
        active.forEach(m -> m.applyTo(player));
    }
}
