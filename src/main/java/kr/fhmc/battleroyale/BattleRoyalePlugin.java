package kr.fhmc.battleroyale;

import kr.fhmc.battleroyale.command.AdminCommand;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.listener.CombatListener;
import kr.fhmc.battleroyale.listener.LobbyProtectionListener;
import kr.fhmc.battleroyale.listener.PlayerConnectionListener;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.world.GameWorldManager;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** 플러그인 진입점: 각 구성 요소를 만들고 연결합니다. */
public final class BattleRoyalePlugin extends JavaPlugin {

    private GameManager game;

    @Override
    public void onEnable() {
        Items.init(this);

        GameSettings settings = new GameSettings(this);
        settings.load();

        GameWorldManager worlds = new GameWorldManager(this);
        worlds.cleanupLeftovers();

        game = new GameManager(this, settings, worlds);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(game), this);
        pm.registerEvents(new CombatListener(game), this);
        pm.registerEvents(new LobbyProtectionListener(settings), this);

        new AdminCommand(this, game).register();
        game.enable();
        getLogger().info("배틀로얄 플러그인이 활성화되었습니다.");
    }

    @Override
    public void onDisable() {
        if (game != null) {
            game.disable();
        }
    }

    public GameManager game() {
        return game;
    }
}
