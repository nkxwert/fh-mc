package kr.fhmc.battleroyale.game;

import java.util.*;
import kr.fhmc.battleroyale.config.ModeRules;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import net.kyori.adventure.text.Component;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReconnectTest {
    private GameManager game;
    private org.mockito.MockedStatic<kr.fhmc.battleroyale.util.Messages> messages;
    private Player player;
    private Participant part;
    private final Map<UUID,Participant> players = new HashMap<>();
    private final Map<UUID,Object> queue = new HashMap<>();

    private void inject(String name, Object value) throws Exception {
        var field = GameManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(game, value);
    }

    @BeforeEach void setup() throws Exception {
        var server = MockBukkit.mock();
        server.addSimpleWorld("world");
        player = server.addPlayer();
        part = new Participant(player.getUniqueId(), player.getName());
        players.put(part.id(), part);
        game = mock(GameManager.class, CALLS_REAL_METHODS);
        var config = new YamlConfiguration();
        config.set("game.soup", true);
        config.set("rules.soup.instant_respawn", false);
        config.set("rules.soup.seconds", 0);
        var round = mock(RoundConfig.class);
        when(round.mode()).thenReturn(ModeRules.read(config));
        when(round.reconnectSeconds()).thenReturn(2);
        inject("round", round);
        inject("participants", players);
        inject("respawns", queue);
        inject("deathLocations", new HashMap<>());
        inject("retention", new DeathRetention());
        inject("standings", new KillRanking.Cache());
        inject("plugin", MockBukkit.load(kr.fhmc.battleroyale.craft.ServerIntegrationTest.Harness.class));
        doReturn(GameState.KILL).when(game).state();
        doReturn(Component.text("test")).when(game).coloredName(any());
        doNothing().when(game).finish(any());
        messages = mockStatic(kr.fhmc.battleroyale.util.Messages.class);
    }
    @AfterEach void stop() { messages.close(); MockBukkit.unmock(); }

    private void die() {
        var event = mock(PlayerDeathEvent.class);
        when(event.getPlayer()).thenReturn(player);
        game.handleDeath(event);
        assertTrue(queue.containsKey(part.id()));
    }

    @Test void timelyReturnKeepsSameCountdown() throws Exception {
        inject("sidebar", mock(kr.fhmc.battleroyale.display.SidebarDisplay.class));
        inject("bossBar", mock(kr.fhmc.battleroyale.display.BossBarDisplay.class));
        doNothing().when(game).makeSpectator(player);
        die();
        Object timer = queue.get(part.id());
        game.handleQuit(player);
        assertFalse(part.online());
        game.tickOfflineParticipants();
        game.handleJoin(player);
        assertTrue(part.online());
        for (int i = 0; i < 5; i++) game.tickOfflineParticipants();
        assertSame(timer, queue.get(part.id()));
        verify(game, never()).finish(any());
    }

    @Test void queuedQuitExpiresOnce() {
        die();
        game.handleQuit(player);
        game.tickOfflineParticipants();
        assertTrue(queue.containsKey(part.id()));
        game.tickOfflineParticipants();
        game.tickOfflineParticipants();
        assertTrue(queue.isEmpty());
        assertEquals(1, part.deaths());
        verify(game).finish(WinResult.draw("처치 없음"));
    }

    @Test void lastSurvivorDoesNotWinButEmptyMatchUsesKills() {
        var other = new Participant(UUID.randomUUID(), "other");
        players.put(other.id(), other);
        other.addKill();
        game.eliminate(other, null, "test");
        verify(game, never()).finish(any());
        die();
        verify(game, never()).finish(any());
        when(game.round().reconnectSeconds()).thenReturn(0);
        game.handleQuit(player);
        verify(game).finish(new WinResult(List.of(other.id()), "최다 킬", -1));
    }

    @Test void noPlayersOrRespawnsEndsMatch() {
        players.clear();
        var other = new Participant(UUID.randomUUID(), "other");
        players.put(other.id(), other);
        game.eliminate(other, null, "test");
        verify(game).finish(WinResult.draw("처치 없음"));
    }
}
