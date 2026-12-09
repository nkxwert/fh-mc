package kr.fhmc.battleroyale;

import kr.fhmc.battleroyale.command.AdminCommand;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.gui.MenuListener;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.listener.ChatListener;
import kr.fhmc.battleroyale.listener.CombatListener;
import kr.fhmc.battleroyale.listener.RulesListener;
import kr.fhmc.battleroyale.listener.LobbyProtectionListener;
import kr.fhmc.battleroyale.listener.PlayerConnectionListener;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.world.GameWorldManager;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** 플러그인 진입점: 각 구성 요소를 만들고 연결합니다. */
public final class BattleRoyalePlugin extends JavaPlugin {

    private GameManager game;
    private MenuManager menus;

    @Override
    public void onEnable() {
        Items.init(this);

        GameSettings settings = new GameSettings(this);
        settings.load();

        GameWorldManager worlds = new GameWorldManager(this);
        worlds.cleanupLeftovers();

        game = new GameManager(this, settings, worlds);
        menus = new MenuManager(this, game, settings);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(game), this);
        pm.registerEvents(new CombatListener(game), this);
        pm.registerEvents(new ChatListener(game), this);
        pm.registerEvents(new RulesListener(game), this);
        pm.registerEvents(new LobbyProtectionListener(settings, menus), this);
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(menus.chatInput(), this);

        new AdminCommand(this, game, menus).register();
        game.enable();
        getLogger().info("배틀로얄 플러그인이 활성화되었습니다.");
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
        if (game != null) {
            game.disable();
        }
    }

    public GameManager game() {
        return game;
    }
}
