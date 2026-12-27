package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.game.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static org.mockito.Mockito.*;

class PrepArrivalTest {
    private GameManager game;
    private Player player;
    private Participant part;
    private PrepPhase prep;
    private CompletableFuture<Boolean> teleport;

    @BeforeEach void setup() {
        MockBukkit.mock();
        var world = mock(World.class);
        player = mock(Player.class);
        part = new Participant(UUID.randomUUID(), "tester");
        when(player.getUniqueId()).thenReturn(part.id());
        when(player.isOnline()).thenReturn(true);
        when(player.getWorld()).thenReturn(world);
        var at = new Location(world, 2, 65, 3);
        teleport = new CompletableFuture<>();
        when(player.teleportAsync(at)).thenReturn(teleport);
        game = mock(GameManager.class);
        var round = mock(RoundConfig.class);
        var config = new YamlConfiguration();
        config.set("game.soup",true);
        when(round.mode()).thenReturn(ModeRules.read(config));
        when(round.prepSeconds()).thenReturn(4);
        when(game.round()).thenReturn(round);
        when(game.participants()).thenReturn(List.of(part));
        when(game.participant(part.id())).thenReturn(part);
        when(game.state()).thenReturn(GameState.PREP);
        prep = new PrepPhase(game,world,Map.of(part.id(), at));
        when(game.phase()).thenReturn(prep);
        prep.place(player,part,at,4);
        verify(game).freeze(part.id(),5);
    }
    @AfterEach void stop() { MockBukkit.unmock(); }

    @Test void skippingPrepReleasesMovement() {
        prep.exit();
        verify(game).unfreeze(part.id());
    }

    @Test void lateArrivalGetsKitWithoutSecondFreeze() {
        prep.exit();
        when(game.state()).thenReturn(GameState.KILL);
        when(game.phase()).thenReturn(mock(KillPhase.class));
        teleport.complete(true);
        verify(game).equip(player);
        verify(game,never()).freeze(part.id(),3);
    }

    @Test void cancelledArrivalDoesNotGiveLobbyKit() {
        teleport.complete(false);
        verify(game,never()).equip(player);
        verify(game).unfreeze(part.id());
        verify(game).eliminate(eq(part),isNull(),anyString());
    }

    @Test void failedArrivalReleasesPlayer() {
        teleport.completeExceptionally(new IllegalStateException("chunk unavailable"));
        verify(game).unfreeze(part.id());
        verify(game,never()).equip(player);
        verify(game).eliminate(eq(part),isNull(),anyString());
    }

    @Test void previousLifeCannotReceiveAnotherKit() {
        part.eliminate(0,1);
        part.revive();
        teleport.complete(true);
        verify(game,never()).equip(player);
    }
}
