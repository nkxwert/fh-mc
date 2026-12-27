package kr.fhmc.battleroyale;

import kr.fhmc.battleroyale.command.AdminCommand;
import kr.fhmc.battleroyale.command.StatsCommand;
import kr.fhmc.battleroyale.command.TopCommand;
import kr.fhmc.battleroyale.display.LeaderboardDisplay;
import kr.fhmc.battleroyale.preset.PresetManager;
import kr.fhmc.battleroyale.stats.StatsService;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.gui.MenuListener;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.listener.ChatListener;
import kr.fhmc.battleroyale.listener.CombatListener;
import kr.fhmc.battleroyale.listener.FreezeListener;
import kr.fhmc.battleroyale.listener.RulesListener;
import kr.fhmc.battleroyale.listener.SwapListener;
import kr.fhmc.battleroyale.listener.LobbyProtectionListener;
import kr.fhmc.battleroyale.listener.PlayerConnectionListener;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.world.GameWorldManager;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** 플러그인 진입점: 각 구성 요소를 만들고 연결합니다. */
public class BattleRoyalePlugin extends JavaPlugin {

    private GameManager game;
    private MenuManager menus;
    private StatsService stats;
    private PresetManager presets;
    private LeaderboardDisplay leaderboards;

    @Override
    public void onEnable() {
        Items.init(this);

        GameSettings settings = new GameSettings(this);
        settings.load();

        GameWorldManager worlds = new GameWorldManager(this);
        worlds.cleanupLeftovers();

        stats = new StatsService(this);
        stats.open();

        game = new GameManager(this, settings, worlds, stats);
        menus = new MenuManager(this, game, settings);
        presets = new PresetManager(this, settings, menus::isItemEditorBusy);
        presets.createDefaultsIfMissing();
        menus.setPresets(presets);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(game), this);
        pm.registerEvents(new CombatListener(game), this);
        pm.registerEvents(new kr.fhmc.battleroyale.listener.EquipmentRules(game), this);
        pm.registerEvents(new kr.fhmc.battleroyale.listener.SoupListener(game), this);
        pm.registerEvents(new ChatListener(game), this);
        pm.registerEvents(new RulesListener(game), this);
        pm.registerEvents(new SwapListener(game, this), this);
        pm.registerEvents(new FreezeListener(game), this);
        pm.registerEvents(new LobbyProtectionListener(settings, menus), this);
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(menus.chatInput(), this);

        leaderboards = new LeaderboardDisplay(this, settings, stats);
        pm.registerEvents(leaderboards, this);
        game.setOnRecorded(leaderboards::refresh);

        new AdminCommand(this, game, menus, presets).register();
        new StatsCommand(this, menus).register();
        game.crafting().enable(menus);
        new TopCommand(this, game).register();
        game.enable();
        leaderboards.start();
        getLogger().info("배틀로얄 플러그인이 활성화되었습니다.");
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
        if (game != null) {
            game.crafting().disable();
            game.disable();
        }
        if (leaderboards != null) {
            leaderboards.stop();
        }
        if (stats != null) {
            stats.close(); // 저장 중인 판이 있으면 끝날 때까지 기다립니다.
        }
    }

    public GameManager game() {
        return game;
    }

    public LeaderboardDisplay leaderboards() {
        return leaderboards;
    }
}
