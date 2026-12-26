package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.util.PlayerReset;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeathRetentionTest {
    private PlayerMock player;
    private final DeathRetention keep = new DeathRetention();
    private final YamlConfiguration config = new YamlConfiguration();

    @BeforeEach void start() {
        var server = MockBukkit.mock();
        server.addSimpleWorld("world");
        player = server.addPlayer();
        config.set("game.soup", true);
    }

    @AfterEach void stop() { MockBukkit.unmock(); }

    @Test void keepItemsAndXpAcrossSpectatorAndRespawn() {
        var inv = player.getInventory();
        inv.setItem(0, ItemStack.of(Material.IRON_SWORD));
        inv.setItem(7, ItemStack.of(Material.MUSHROOM_STEW));
        inv.setItem(32, ItemStack.of(Material.CACTUS, 16));
        inv.setHelmet(ItemStack.of(Material.DIAMOND_HELMET));
        inv.setItemInOffHand(ItemStack.of(Material.BOWL, 5));
        player.getEnderChest().setItem(2, ItemStack.of(Material.EMERALD, 4));
        player.setLevel(13);
        player.setExp(0.625f);
        var before = inv.getContents().clone();
        var drops = new ArrayList<>(List.of(ItemStack.of(Material.IRON_SWORD)));
        var event = mock(PlayerDeathEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getDrops()).thenReturn(drops);
        keep.onDeath(event, ModeRules.read(config));
        verify(event).setKeepInventory(true);
        verify(event).setKeepLevel(true);
        verify(event).setDroppedExp(0);
        assertTrue(drops.isEmpty());
        var id = player.getUniqueId();
        PlayerReset.reset(player, GameMode.SPECTATOR, keep.pending(id));
        PlayerReset.reset(player, GameMode.SPECTATOR, keep.pending(id));
        PlayerReset.reset(player, GameMode.SURVIVAL, keep.consume(id));
        assertArrayEquals(before, inv.getContents());
        assertEquals(4, player.getEnderChest().getItem(2).getAmount());
        assertEquals(13, player.getLevel());
        assertEquals(0.625f, player.getExp());
        assertFalse(keep.consume(id));
        PlayerReset.reset(player, GameMode.ADVENTURE);
        assertTrue(inv.isEmpty());
        assertEquals(0, player.getLevel());
    }

    @Test void disabledOrBattleRoyaleLeavesDeathUntouched() {
        var event = mock(PlayerDeathEvent.class);
        config.set("rules.soup.keep_inventory", false);
        keep.onDeath(event, ModeRules.read(config));
        config.set("game.soup", false);
        config.set("rules.battle.keep_inventory", true);
        keep.onDeath(event, ModeRules.read(config));
        verifyNoInteractions(event);
    }

    @Test void clearBetweenRoundsEvenWithManualRevival() {
        config.set("rules.soup.respawn", false);
        var event = mock(PlayerDeathEvent.class);
        when(event.getPlayer()).thenReturn(player);
        keep.onDeath(event, ModeRules.read(config));
        assertTrue(keep.pending(player.getUniqueId()));
        keep.clear();
        assertFalse(keep.pending(player.getUniqueId()));
    }
}
