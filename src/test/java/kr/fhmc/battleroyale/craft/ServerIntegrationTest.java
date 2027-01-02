package kr.fhmc.battleroyale.craft;

import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import kr.fhmc.battleroyale.listener.EquipmentRules;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.gui.MenuListener;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.world.GameWorldManager;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import kr.fhmc.battleroyale.listener.CombatListener;
import kr.fhmc.battleroyale.game.RoundConfig;
import kr.fhmc.battleroyale.game.TeamManager;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

public class ServerIntegrationTest {
    private ServerMock server;
    private Harness plugin;
    private PlayerMock player;

    /** 스코어보드와 월드 생성은 제외하고 실제 조합법 등록, 메뉴, 이벤트 처리를 실행합니다. */
    public static class Harness extends BattleRoyalePlugin {
        public GameManager match;
        public Crafting crafting;
        public MenuManager menus;

        @Override public void onEnable() {
            match = mock(GameManager.class);
            when(match.plugin()).thenReturn(this);
            var round = mock(RoundConfig.class);
            when(match.round()).thenReturn(round);
            when(round.mode()).thenReturn(kr.fhmc.battleroyale.config.ModeRules.read(getConfig()));
            when(match.state()).thenReturn(GameState.PREP);
            when(match.isAliveParticipant(any(Player.class))).thenReturn(true);
            var worlds = mock(GameWorldManager.class);
            when(worlds.isGameWorld(any(World.class))).thenReturn(true);
            when(match.worlds()).thenReturn(worlds);
            crafting = new Crafting(match);
            when(match.crafting()).thenReturn(crafting);
            getServer().getPluginManager().registerEvents(new MenuListener(), this);
            menus = new MenuManager(this, match, new GameSettings(this));
            crafting.enable(menus);
        }
        @Override public void onDisable() {
            if (crafting != null) crafting.disable();
        }
    }

    @AfterEach void stop() { MockBukkit.unmock(); }

    @BeforeEach void setup() {
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        plugin = MockBukkit.load(Harness.class);
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
    }

    @Test void startup() {
        assertEquals(27, plugin.crafting.store().entries().size());
        for (var f : plugin.crafting.store().entries()) {
            Recipe r = server.getRecipe(new NamespacedKey(plugin, "craft_" + f.id()));
            assertNotNull(r, f.id());
            assertEquals(Material.valueOf(f.result()), r.getResult().getType());
            assertEquals(!f.abilities().isEmpty(), plugin.crafting.marked(r.getResult()));
        }
    }

    private Recipe recipe(String id) {
        return server.getRecipe(new NamespacedKey(plugin, "craft_" + id));
    }

    private void use(ItemStack held) {
        player.getInventory().setItemInMainHand(held);
        server.getPluginManager().callEvent(new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR,
                held, null, org.bukkit.block.BlockFace.SELF, EquipmentSlot.HAND));
    }

    private void openBook() {
        plugin.crafting.give(player);
        assertTrue(player.getInventory().contains(Material.BOOK));
        use(player.getInventory().getItem(player.getInventory().first(Material.BOOK)));
        server.getScheduler().performTicks(2);
        assertEquals(45, player.getOpenInventory().getTopInventory().getSize());
    }

    private void click(int slot) {
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                slot, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
    }

    private void supplyCoal() {
        player.getInventory().addItem(ItemStack.of(Material.STICK, 3), ItemStack.of(Material.COBBLESTONE, 2));
    }

    @Test void guideConsumesOnce() {
        openBook();
        supplyCoal();
        click(0);
        click(0);
        assertTrue(player.getInventory().contains(Material.CHARCOAL, 4));
        assertFalse(player.getInventory().contains(Material.CHARCOAL, 5));
        assertFalse(player.getInventory().contains(Material.STICK));
    }

    @Test void guideBlocksPausedSpectatorAndFrozen() {
        openBook();
        supplyCoal();
        when(plugin.match.isPaused()).thenReturn(true);
        click(0);
        when(plugin.match.isPaused()).thenReturn(false);
        player.setGameMode(GameMode.SPECTATOR);
        click(0);
        player.setGameMode(GameMode.SURVIVAL);
        when(plugin.match.isFrozen(player.getUniqueId())).thenReturn(true);
        click(0);
        assertTrue(player.getInventory().contains(Material.STICK, 3));
        assertFalse(player.getInventory().contains(Material.CHARCOAL));
    }

    @Test void armorAndDash() {
        openBook();
        player.getInventory().setHelmet(recipe("cave_helm").getResult());
        server.getScheduler().performTicks(20);
        assertTrue(player.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        var quill = recipe("wind_quill").getResult();
        use(quill);
        assertTrue(player.getVelocity().length() > 0);
        player.setVelocity(new Vector());
        use(quill);
        assertEquals(0.0, player.getVelocity().length());
        plugin.crafting.reset();
        use(quill);
        assertTrue(player.getVelocity().length() > 0);
    }

    private String recommendation() {
        var item = player.getWorld().dropItem(player.getLocation(), ItemStack.of(Material.COBBLESTONE));
        server.getPluginManager().callEvent(new EntityPickupItemEvent(player, item, 0));
        server.getScheduler().performTicks(2);
        // 조약돌은 급속 제철에도 쓰이므로 같은 틱의 추천을 모두 확인합니다.
        String coal = null;
        for (var message = player.nextComponentMessage(); message != null; message = player.nextComponentMessage()) {
            if (message.children().isEmpty()) continue;
            var click = message.children().getLast().clickEvent();
            if (click == null) continue;
            var payload = assertInstanceOf(net.kyori.adventure.text.event.ClickEvent.Payload.Text.class, click.payload());
            if (payload.value().endsWith("_coal")) {
                assertTrue(payload.value().startsWith("/조합법 "));
                coal = payload.value().split(" ")[1];
            }
        }
        assertNotNull(coal);
        return coal;
    }

    @Test void pickupToChatAndRoundReset() {
        supplyCoal();
        String token = recommendation();
        assertEquals(1, plugin.crafting.follow(player, token));
        assertTrue(player.getInventory().contains(Material.CHARCOAL, 4));
        plugin.crafting.reset();
        supplyCoal();
        assertEquals(0, plugin.crafting.follow(player, token));
        assertTrue(player.getInventory().contains(Material.STICK, 3));
    }

    @Test void tableLimitSharedWithChat() {
        var event = mock(CraftItemEvent.class);
        Recipe recipe = recipe("coal");
        when(event.getRecipe()).thenReturn(recipe);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getClick()).thenReturn(ClickType.LEFT);
        when(event.getAction()).thenReturn(InventoryAction.PICKUP_ALL);
        when(event.getCurrentItem()).thenReturn(recipe.getResult());
        supplyCoal();
        String token = recommendation();
        for (int i = 0; i < 4; i++) {
            plugin.crafting.table(event);
            verify(event, never()).setCancelled(true);
            plugin.crafting.recordTableCraft(event);
        }
        plugin.crafting.follow(player, token);
        assertTrue(player.getInventory().contains(Material.STICK, 3));
        plugin.crafting.table(event);
        verify(event).setCancelled(true);
    }

    @Test void adminEditAndDisable() throws Exception {
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        player.setOp(true);
        player.addAttachment(plugin,"battleroyale.admin",true);
        plugin.menus.open(new RecipeMenu(plugin.menus, player));
        server.getScheduler().performTicks(2);
        click(0);
        server.getScheduler().performTicks(2);
        click(34);
        server.getScheduler().performTicks(2);
        click(49);
        server.getScheduler().performTicks(2);
        assertFalse(plugin.crafting.store().entries().getFirst().enabled());
        assertNull(recipe("coal"));
        assertNotNull(recipe("iron"));
    }

    @Test void phaseSwitchWhileGuideIsOpen() {
        openBook();
        var f = plugin.crafting.store().entries().get(21);
        assertEquals("forge_pick", f.id());
        f.needs().forEach((type, count) -> player.getInventory().addItem(ItemStack.of(Material.valueOf(type), count)));
        when(plugin.match.state()).thenReturn(GameState.KILL);
        click(21);
        assertFalse(player.getInventory().contains(Material.IRON_PICKAXE));
        assertTrue(player.getInventory().contains(Material.FURNACE));
    }

    @Test void fullPackAndHintRecovery() {
        var bag = player.getInventory();
        for (int i = 0; i < bag.getStorageContents().length; i++) bag.setItem(i, ItemStack.of(Material.STONE, 64));
        bag.setItem(0, ItemStack.of(Material.STICK, 64));
        bag.setItem(1, ItemStack.of(Material.COBBLESTONE, 64));
        assertTrue(recommendation().startsWith("view_"));
        bag.setItem(35, ItemStack.of(Material.STICK, 3));
        String token = recommendation();
        assertFalse(token.startsWith("view_"));
        plugin.crafting.follow(player, token);
        assertEquals(64, bag.getItem(0).getAmount());
        assertEquals(62, bag.getItem(1).getAmount());
        assertEquals(Material.CHARCOAL, bag.getItem(35).getType());
    }

    @Test void renamedFeatherCannotDash() {
        var copy = ItemStack.of(Material.FEATHER);
        copy.editMeta(meta -> meta.displayName(recipe("wind_quill").getResult().getItemMeta().displayName()));
        player.setVelocity(new Vector());
        use(copy);
        assertEquals(0.0, player.getVelocity().length());
    }

    @Test void cancelledAndBulkTableCraftsDoNotSpendLimit() {
        openBook();
        var event = mock(CraftItemEvent.class);
        when(event.getRecipe()).thenReturn(recipe("coal"));
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getHandlers()).thenReturn(InventoryClickEvent.getHandlerList());
        when(event.getClick()).thenReturn(ClickType.SHIFT_LEFT);
        when(event.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        var cancelled = new java.util.concurrent.atomic.AtomicBoolean(true);
        when(event.isCancelled()).thenAnswer(i -> cancelled.get());
        doAnswer(i -> { cancelled.set(i.getArgument(0)); return null; }).when(event).setCancelled(anyBoolean());
        player.closeInventory();
        player.openInventory(Bukkit.createInventory(null, 9));
        when(event.getView()).thenReturn(player.getOpenInventory());
        server.getPluginManager().callEvent(event);
        cancelled.set(false);
        server.getPluginManager().callEvent(event);
        assertTrue(cancelled.get());
        use(player.getInventory().getItemInMainHand());
        server.getScheduler().performTicks(2);
        for (int i = 0; i < 4; i++) {
            supplyCoal();
            click(0);
        }
        assertTrue(player.getInventory().contains(Material.CHARCOAL, 16));
    }

    @Test void pausedKillPhaseBlocksMeleeAndArrowsButResumeRestoresCombat() {
        var target = server.addPlayer();
        target.setGameMode(GameMode.SURVIVAL);
        var arrow = mock(org.bukkit.entity.AbstractArrow.class);
        when(arrow.getShooter()).thenReturn(player);
        when(plugin.match.state()).thenReturn(GameState.KILL);
        server.getPluginManager().registerEvents(new CombatListener(plugin.match), plugin);
        when(plugin.match.isPaused()).thenReturn(true);
        verify(hit(target, player)).setCancelled(true);
        verify(hit(target, arrow)).setCancelled(true);
        when(plugin.match.isPaused()).thenReturn(false);
        verify(hit(target, player), never()).setCancelled(true);
        verify(hit(target, arrow), never()).setCancelled(true);
    }

    @Test void combatRulesAndDrain() throws Exception {
        plugin.crafting.store().change(plugin.crafting.store().revision(),
            y -> y.set("blood_edge.abilities.slot1.chance", 100), plugin.crafting::install);
        var victim = server.addPlayer();
        victim.setGameMode(GameMode.SURVIVAL);
        player.getInventory().setItemInMainHand(recipe("blood_edge").getResult());
        player.setHealth(10);
        var teams = mock(TeamManager.class);
        when(plugin.match.teams()).thenReturn(teams);
        when(plugin.match.isTeamGame()).thenReturn(true);
        when(teams.sameTeam(any(), any())).thenReturn(true);
        server.getPluginManager().registerEvents(new CombatListener(plugin.match), plugin);
        hit(victim);
        assertEquals(10, player.getHealth());
        when(plugin.match.state()).thenReturn(GameState.KILL);
        hit(victim);
        assertEquals(10, player.getHealth());
        when(teams.sameTeam(any(), any())).thenReturn(false);
        hit(victim);
        assertEquals(12, player.getHealth());
        hit(victim);
        assertEquals(12, player.getHealth());
    }

    @Test void arrowUsesFiringWeaponAndArmorReducesDamage() throws Exception {
        plugin.crafting.store().change(plugin.crafting.store().revision(), y -> {
            y.set("frost_string.abilities.slot1.chance", 100);
            y.set("guard_plate.abilities.slot1.chance", 100);
        }, plugin.crafting::install);
        when(plugin.match.state()).thenReturn(GameState.KILL);
        when(plugin.match.round()).thenReturn(mock(RoundConfig.class));
        var victim = server.addPlayer();
        victim.setGameMode(GameMode.SURVIVAL);
        victim.getInventory().setChestplate(recipe("guard_plate").getResult());
        var arrow = mock(org.bukkit.entity.AbstractArrow.class);
        var bow = recipe("frost_string").getResult();
        when(arrow.getWeapon()).thenReturn(bow);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.STICK));
        var event = hit(victim, arrow);
        verify(event).setDamage(2.0);
        assertTrue(victim.hasPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test void miningConvertsRawIron() {
        player.getInventory().setItemInMainHand(recipe("forge_pick").getResult());
        var drop = player.getWorld().dropItem(player.getLocation(), ItemStack.of(Material.RAW_IRON));
        var e = mock(org.bukkit.event.block.BlockDropItemEvent.class);
        var block = mock(org.bukkit.block.BlockState.class);
        when(block.getType()).thenReturn(Material.IRON_ORE);
        when(e.getBlockState()).thenReturn(block);
        when(e.getPlayer()).thenReturn(player);
        when(e.getItems()).thenReturn(java.util.List.of(drop));
        when(e.getHandlers()).thenReturn(org.bukkit.event.block.BlockDropItemEvent.getHandlerList());
        server.getPluginManager().callEvent(e);
        assertEquals(Material.IRON_INGOT, drop.getItemStack().getType());
        assertTrue(drop.getItemStack().getAmount() == 1 || drop.getItemStack().getAmount() == 2);
    }

    @Test void killBonusRespectsCooldown() {
        when(plugin.match.state()).thenReturn(GameState.KILL);
        when(plugin.match.round()).thenReturn(mock(RoundConfig.class));
        player.setHealth(10);
        player.getInventory().setItemInMainHand(recipe("victor_axe").getResult());
        var source = mock(org.bukkit.damage.DamageSource.class);
        when(source.getCausingEntity()).thenReturn(player);
        when(source.getDirectEntity()).thenReturn(player);
        var e = mock(org.bukkit.event.entity.PlayerDeathEvent.class);
        when(e.getHandlers()).thenReturn(org.bukkit.event.entity.PlayerDeathEvent.getHandlerList());
        when(e.getDamageSource()).thenReturn(source);
        var victim = server.addPlayer();
        when(e.getPlayer()).thenReturn(victim);
        server.getPluginManager().callEvent(e);
        server.getPluginManager().callEvent(e);
        assertEquals(13, player.getHealth());
    }

    private void hit(Player victim) { hit(victim, player); }

    private EntityDamageByEntityEvent hit(Player victim, org.bukkit.entity.Entity direct) {
        var event = mock(EntityDamageByEntityEvent.class);
        var source = mock(org.bukkit.damage.DamageSource.class);
        when(source.getCausingEntity()).thenReturn(player);
        when(event.getDamageSource()).thenReturn(source);
        when(event.getDamager()).thenReturn(direct);
        when(event.getDamage()).thenReturn(4.0);
        when(event.getEntity()).thenReturn(victim);
        when(event.getFinalDamage()).thenReturn(4.0);
        when(event.getCause()).thenReturn(direct == player ? EntityDamageEvent.DamageCause.ENTITY_ATTACK
                : EntityDamageEvent.DamageCause.PROJECTILE);
        when(event.getHandlers()).thenReturn(EntityDamageEvent.getHandlerList());
        server.getPluginManager().callEvent(event);
        return event;
    }

    private void soup() {
        plugin.getConfig().set("game.soup",true);
        when(plugin.match.round().mode()).thenReturn(kr.fhmc.battleroyale.config.ModeRules.read(plugin.getConfig()));
    }

    @Test void soupHealingAndPause() {
        soup();
        server.getPluginManager().registerEvents(new kr.fhmc.battleroyale.listener.SoupListener(plugin.match),plugin);
        player.setHealth(8);
        when(plugin.match.isPaused()).thenReturn(true);
        use(ItemStack.of(Material.MUSHROOM_STEW));
        assertEquals(8,player.getHealth());
        when(plugin.match.isPaused()).thenReturn(false);
        use(ItemStack.of(Material.MUSHROOM_STEW));
        assertEquals(15,player.getHealth());
        assertEquals(Material.BOWL,player.getInventory().getItemInMainHand().getType());
        use(ItemStack.of(Material.MUSHROOM_STEW));
        assertEquals(15,player.getHealth());
        server.getScheduler().performTicks(1);
        use(ItemStack.of(Material.MUSHROOM_STEW));
        assertEquals(20,player.getHealth());
        server.getScheduler().performTicks(1);
        use(ItemStack.of(Material.MUSHROOM_STEW));
        assertEquals(Material.MUSHROOM_STEW,player.getInventory().getItemInMainHand().getType());
    }

    @Test void soupGuideUsesIngredientsAndHonorsToggle() {
        soup();
        openBook();
        player.getInventory().addItem(ItemStack.of(Material.BOWL,2),ItemStack.of(Material.CACTUS,2));
        click(1);
        assertTrue(player.getInventory().contains(Material.MUSHROOM_STEW));
        plugin.getConfig().set("rules.soup.mix",false);
        soup();
        click(1);
        assertFalse(player.getInventory().contains(Material.MUSHROOM_STEW,2));
        assertTrue(player.getInventory().contains(Material.CACTUS));
    }

    @Test void modeMenuAndRules() {
        player.setOp(true);
        player.addAttachment(plugin,"battleroyale.admin",true);
        var settings=plugin.menus.settings();
        settings.load();
        when(plugin.match.settings()).thenReturn(settings);
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        var modifiers = new kr.fhmc.battleroyale.modifier.ModifierManager(plugin,plugin.match);
        when(plugin.match.modifiers()).thenReturn(modifiers);
        plugin.menus.openMain(player);
        server.getScheduler().performTicks(22);
        var main = player.getOpenInventory().getTopInventory();
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, main.getItem(20).getType());
        assertEquals(Material.ENCHANTED_BOOK, main.getItem(15).getType());
        click(15);
        server.getScheduler().performTicks(2);
        var rules = player.getOpenInventory().getTopInventory();
        assertEquals(Material.MUSHROOM_STEW,rules.getItem(19).getType());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE,rules.getItem(20).getType());
        click(19);
        server.getScheduler().performTicks(2);
        assertTrue(settings.mode().soup());
        assertEquals(Material.CLOCK,rules.getItem(20).getType());
        assertEquals(Material.TOTEM_OF_UNDYING,rules.getItem(30).getType());
        click(30);
        server.getScheduler().performTicks(2);
        assertTrue(settings.mode().survival());
        assertEquals(Material.BARRIER,rules.getItem(20).getType());
        click(30);
        server.getScheduler().performTicks(2);
        assertTrue(settings.mode().killRace());
        assertFalse(settings.mode().arena());
        assertEquals(Material.FILLED_MAP, rules.getItem(26).getType());
        click(26);
        server.getScheduler().performTicks(2);
        assertTrue(settings.mode().arena());
        assertEquals(96, settings.mode().mapSize(1200));
        click(20);
        server.getScheduler().performTicks(2);
        assertEquals(1260,settings.mode().duration());
        click(28);
        server.getScheduler().performTicks(2);
        assertEquals(Material.ENDER_CHEST, player.getOpenInventory().getItem(22).getType());
        assertTrue(settings.mode().keepInventory());
        assertEquals(Material.TOTEM_OF_UNDYING, player.getOpenInventory().getItem(23).getType());
        assertTrue(settings.mode().instantRespawn());
        for (var flag : java.util.List.of(Flag.BLOCK_HIT, Flag.NO_OFFHAND, Flag.WEAK_AXES, Flag.UNLIMITED_DURABILITY))
            assertTrue(settings.mode().on(flag));
        for (int slot : new int[]{40,41,42,43,37,38,39}) {
            click(slot);
            server.getScheduler().performTicks(2);
        }
        for (var flag : java.util.List.of(Flag.BLOCK_HIT, Flag.NO_OFFHAND, Flag.WEAK_AXES, Flag.UNLIMITED_DURABILITY))
            assertFalse(settings.mode().on(flag));
        assertFalse(settings.mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.RECIPE_CHAT));
        assertFalse(settings.mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.RECIPE_TOAST));
        assertFalse(settings.mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.RECIPE_BOOK));
        click(23);
        server.getScheduler().performTicks(2);
        assertFalse(settings.mode().instantRespawn());
        assertEquals(3,settings.mode().respawnDelay());
        assertTrue(settings.mode().keepInventory());
        click(22);
        server.getScheduler().performTicks(2);
        assertFalse(settings.mode().keepInventory());
        click(1);
        assertFalse(settings.mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.MIX));
        server.getScheduler().performTicks(2);
        click(45);
        server.getScheduler().performTicks(2);
        assertEquals(Material.MUSHROOM_STEW,player.getOpenInventory().getItem(19).getType());
        click(19);
        server.getScheduler().performTicks(2);
        assertFalse(settings.mode().soup());
        assertFalse(settings.mode().arena());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE,player.getOpenInventory().getItem(20).getType());
        click(19);
        server.getScheduler().performTicks(2);
        assertEquals(1260,settings.mode().duration());
        assertFalse(settings.mode().keepInventory());
        assertFalse(settings.mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.MIX));
    }

    @Test void hiddenRecipesCanStillBeCrafted() {
        plugin.getConfig().set("rules.soup.recipe_chat",false);
        plugin.getConfig().set("rules.soup.recipe_book",false);
        soup();
        plugin.crafting.give(player);
        assertFalse(player.getInventory().contains(Material.BOOK));
        player.getInventory().addItem(ItemStack.of(Material.BOWL),ItemStack.of(Material.CACTUS));
        var item = player.getWorld().dropItem(player.getLocation(), ItemStack.of(Material.CACTUS));
        server.getPluginManager().callEvent(new EntityPickupItemEvent(player, item, 0));
        server.getScheduler().performTicks(2);
        assertNull(player.nextComponentMessage());
        var craft = mock(CraftItemEvent.class);
        var recipe = server.getRecipe(new NamespacedKey(plugin,"mix_builtin_soup_cactus"));
        assertNotNull(recipe);
        when(craft.getRecipe()).thenReturn(recipe);
        when(craft.getWhoClicked()).thenReturn(player);
        plugin.crafting.table(craft);
        verify(craft,never()).setCancelled(true);
    }

    @Test void toastOffDoesNotPreventDiscoveryOrAffectLobby() {
        plugin.getConfig().set("rules.soup.recipe_toast",false);
        soup();
        var key = NamespacedKey.minecraft("mushroom_stew");
        var discovery = new org.bukkit.event.player.PlayerRecipeDiscoverEvent(player,key,true);
        server.getPluginManager().callEvent(discovery);
        assertFalse(discovery.shouldShowNotification());
        assertFalse(discovery.isCancelled());
        when(plugin.match.isAliveParticipant(player)).thenReturn(false);
        var lobby = new org.bukkit.event.player.PlayerRecipeDiscoverEvent(player,key,true);
        server.getPluginManager().callEvent(lobby);
        assertTrue(lobby.shouldShowNotification());
    }

    @Test void allSoupCombinationsAndSwitches() {
        soup();
        for(String type:java.util.List.of("cactus","cocoa","poppy","dandelion","both")) {
            Recipe recipe=server.getRecipe(new NamespacedKey(plugin,"mix_builtin_soup_"+type));
            assertInstanceOf(ShapelessRecipe.class,recipe);
            assertEquals(Material.MUSHROOM_STEW,recipe.getResult().getType());
            var event=mock(CraftItemEvent.class);
            when(event.getRecipe()).thenReturn(recipe);
            when(event.getWhoClicked()).thenReturn(player);
            plugin.crafting.table(event);
            verify(event,never()).setCancelled(true);
            plugin.getConfig().set("rules.soup."+type,false);
            soup();
            plugin.crafting.table(event);
            verify(event).setCancelled(true);
        }
        var coal=mock(CraftItemEvent.class);
        Recipe original=recipe("coal");
        when(coal.getRecipe()).thenReturn(original);
        when(coal.getWhoClicked()).thenReturn(player);
        when(coal.getClick()).thenReturn(ClickType.LEFT);
        when(coal.getAction()).thenReturn(InventoryAction.PICKUP_ALL);
        when(coal.getCurrentItem()).thenReturn(original.getResult());
        plugin.crafting.table(coal);
        verify(coal).setCancelled(true);
    }

    @Test void vanillaSoupRestrictionOnlyInMatch() {
        plugin.getConfig().set("rules.soup.vanilla",false);
        soup();
        var vanilla=new ShapelessRecipe(NamespacedKey.minecraft("mushroom_stew"),ItemStack.of(Material.MUSHROOM_STEW));
        var event=mock(CraftItemEvent.class);
        when(event.getRecipe()).thenReturn(vanilla);
        when(event.getWhoClicked()).thenReturn(player);
        plugin.crafting.table(event);
        verify(event).setCancelled(true);
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        plugin.crafting.table(event);
        verify(event,times(1)).setCancelled(true);
    }

    @Test void deniedSoupDoesNotHeal() {
        soup();
        var held = ItemStack.of(Material.MUSHROOM_STEW);
        player.getInventory().setItemInMainHand(held);
        player.setHealth(6);
        var event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR,
                held, null, org.bukkit.block.BlockFace.SELF, EquipmentSlot.HAND);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        new kr.fhmc.battleroyale.listener.SoupListener(plugin.match).use(event);
        assertEquals(6, player.getHealth());
        assertEquals(Material.MUSHROOM_STEW, player.getInventory().getItemInMainHand().getType());
    }

    private org.bukkit.event.player.PlayerMoveEvent crawl(Material fromHead, Material toHead,
                                                          Material feet, boolean swimming) {
        soup();
        var p = mock(Player.class);
        var world = mock(World.class);
        when(p.getWorld()).thenReturn(world);
        when(p.getPose()).thenReturn(org.bukkit.entity.Pose.SWIMMING);
        when(p.isSwimming()).thenReturn(swimming);
        Location from = new Location(world, 0.95, 65, .5);
        Location to = new Location(world, 1.05, 65, .5);
        // MockBukkit은 Block.isPassable을 구현하지 않아 천장의 충돌 여부만 직접 지정한다.
        for (int x = 0; x <= 1; x++) {
            var head = mock(org.bukkit.block.Block.class);
            var type = x == 0 ? fromHead : toHead;
            when(head.getType()).thenReturn(type);
            when(head.isPassable()).thenReturn(type.isAir());
            when(world.getBlockAt(x,66,0)).thenReturn(head);
            var foot = player.getWorld().getBlockAt(x,65,0);
            foot.setType(x == 0 ? Material.AIR : feet);
            when(world.getBlockAt(x,65,0)).thenReturn(foot);
            when(world.getBlockAt(x == 0 ? from : to)).thenReturn(foot);
        }
        var e = new org.bukkit.event.player.PlayerMoveEvent(p, from, to);
        new kr.fhmc.battleroyale.listener.SoupListener(plugin.match).move(e);
        assertEquals(to, e.getTo());
        return e;
    }

    @Test void crawlSwimmingAtSurface() {
        assertFalse(crawl(Material.AIR, Material.STONE, Material.AIR, true).isCancelled());
    }
    @Test void crawlEnteringWater() {
        assertFalse(crawl(Material.AIR, Material.STONE, Material.WATER, false).isCancelled());
    }
    @Test void crawlTreeOverlap() {
        for (var type : java.util.List.of(Material.OAK_LEAVES, Material.SPRUCE_LOG, Material.AIR))
            assertFalse(crawl(Material.AIR, type, Material.AIR, false).isCancelled());
    }
    @Test void crawlCanEscape() {
        assertFalse(crawl(Material.STONE, Material.AIR, Material.AIR, false).isCancelled());
        assertFalse(crawl(Material.STONE, Material.STONE, Material.AIR, false).isCancelled());
    }
    @Test void crawlTransitionNeverCancelsMovement() {
        assertFalse(crawl(Material.AIR, Material.STONE, Material.AIR, false).isCancelled());
        plugin.getConfig().set("rules.soup.no_crawl", false);
        assertFalse(crawl(Material.AIR, Material.STONE, Material.AIR, false).isCancelled());
    }

    @Test void crawlTrapdoorOnlyAboveOwnHead() {
        soup();
        var listener = new kr.fhmc.battleroyale.listener.SoupListener(plugin.match);
        var p = mock(Player.class);
        var world = player.getWorld();
        when(p.getWorld()).thenReturn(world);
        when(p.getLocation()).thenReturn(new Location(world, 0.5, 65, 0.5));
        var door = mock(org.bukkit.block.data.type.TrapDoor.class);
        when(door.isOpen()).thenReturn(true);
        when(door.getHalf()).thenReturn(org.bukkit.block.data.Bisected.Half.BOTTOM);
        var block = mock(org.bukkit.block.Block.class);
        when(block.getType()).thenReturn(Material.OAK_TRAPDOOR);
        when(block.getBlockData()).thenReturn(door);
        when(block.getY()).thenReturn(66);
        var event = mock(PlayerInteractEvent.class);
        when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(event.getClickedBlock()).thenReturn(block);
        when(event.getPlayer()).thenReturn(p);
        when(block.getX()).thenReturn(1);
        listener.closeTrapdoor(event);
        verify(event, never()).setUseInteractedBlock(any());
        when(block.getX()).thenReturn(0);
        listener.closeTrapdoor(event);
        verify(event).setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
    }
    @Test void equipmentRulesRespectRoundAndWorld() {
        var rules = new EquipmentRules(plugin.match);
        var sword = ItemStack.of(Material.IRON_SWORD);
        var shield = ItemStack.of(Material.SHIELD);
        var swap = new PlayerSwapHandItemsEvent(player, shield, sword);
        rules.swap(swap);
        assertFalse(swap.isCancelled());
        soup();
        rules.swap(swap);
        assertTrue(swap.isCancelled());
        for (var type : java.util.List.of(Material.IRON_SWORD, Material.DIAMOND_CHESTPLATE, Material.IRON_PICKAXE)) {
            var wear = new PlayerItemDamageEvent(player, ItemStack.of(type), 2, 2);
            rules.wear(wear);
            assertTrue(wear.isCancelled());
        }
        when(plugin.match.worlds().isGameWorld(any())).thenReturn(false);
        var wear = new PlayerItemDamageEvent(player, sword, 2, 2);
        rules.wear(wear);
        assertFalse(wear.isCancelled());
    }

    @Test void offhandInventoryAndChestSlots() {
        soup();
        var rules = new EquipmentRules(plugin.match);
        var e = mock(InventoryClickEvent.class);
        when(e.getWhoClicked()).thenReturn(player);
        when(e.getSlot()).thenReturn(40);
        when(e.getAction()).thenReturn(InventoryAction.PLACE_ALL);
        when(e.getClickedInventory()).thenReturn(mock(Inventory.class));
        rules.click(e);
        verify(e,never()).setCancelled(true);
        when(e.getClickedInventory()).thenReturn(player.getInventory());
        rules.click(e);
        verify(e).setCancelled(true);
        when(e.getSlot()).thenReturn(1);
        when(e.getClick()).thenReturn(ClickType.SWAP_OFFHAND);
        rules.click(e);
        verify(e,times(2)).setCancelled(true);
    }

    @Test void offhandKitGoesIntoStorage() {
        var settings = plugin.menus.settings();
        settings.load();
        settings.kit().setItems(java.util.Map.of(40, ItemStack.of(Material.SHIELD)));
        settings.kit().apply(player,0,true);
        assertTrue(player.getInventory().getItemInOffHand().isEmpty());
        assertTrue(player.getInventory().contains(Material.SHIELD));
    }

    @Test void axeMeleeOnly() {
        soup();
        var rules = new EquipmentRules(plugin.match);
        var hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getCause()).thenReturn(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        when(hit.getDamager()).thenReturn(player);
        when(hit.getDamage()).thenReturn(9.0);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_SWORD));
        rules.attack(hit);
        verify(hit,never()).setDamage(anyDouble());
        player.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_AXE));
        rules.attack(hit);
        verify(hit).setDamage(5.0);
        when(hit.getCause()).thenReturn(EntityDamageEvent.DamageCause.PROJECTILE);
        rules.attack(hit);
        verify(hit,times(1)).setDamage(anyDouble());
    }

    @Test void arenaChunksAreAlignedAndBounded() {
        var arena = new kr.fhmc.battleroyale.world.MushroomArena();
        var data = mock(org.bukkit.generator.ChunkGenerator.ChunkData.class);
        arena.generateNoise(player.getWorld(), new java.util.Random(), 0,0,data);
        verify(data).setBlock(0,64,0,Material.SEA_LANTERN);
        verify(data).setBlock(13,70,13,Material.SEA_LANTERN);
        verify(data).setRegion(13,65,13,14,70,14,Material.BONE_BLOCK);
        clearInvocations(data);
        arena.generateNoise(player.getWorld(), new java.util.Random(), -1,-1,data);
        verify(data).setRegion(3,65,3,4,70,4,Material.BONE_BLOCK);
        clearInvocations(data);
        arena.generateNoise(player.getWorld(), new java.util.Random(), 3,0,data);
        verify(data).setBlock(0,70,0,Material.SEA_LANTERN);
        assertEquals(65,arena.getFixedSpawnLocation(player.getWorld(),new java.util.Random()).getBlockY());
    }
    @Test void separateKitLevelsItemsEffectsAndRoundSnapshot() {
        var s = plugin.menus.settings();
        s.load();
        var battle = s.kit(false);
        var soupKit = s.kit(true);
        assertEquals(battle.level(),soupKit.level());
        battle.setLevel(34);
        battle.setItems(java.util.Map.of(0,ItemStack.of(Material.STONE_PICKAXE)));
        battle.setEffects(java.util.List.of());
        soupKit.setLevel(4);
        soupKit.setItems(java.util.Map.of(1,ItemStack.of(Material.DIAMOND_SWORD)));
        soupKit.setEffects(java.util.List.of(new kr.fhmc.battleroyale.config.KitSettings.KitEffect(PotionEffectType.SPEED,0,60)));
        var snapshot = soupKit.snapshot();
        soupKit.setLevel(5);
        s.load();
        assertEquals(4,snapshot.level());
        assertEquals(5,soupKit.level());
        assertEquals(34,battle.level());
        assertEquals(Material.STONE_PICKAXE,battle.items().get(0).getType());
        assertEquals(Material.DIAMOND_SWORD,soupKit.items().get(1).getType());
        assertEquals(PotionEffectType.SPEED,soupKit.effects().getFirst().type());
        assertTrue(battle.effects().isEmpty());
    }

    @Test void editOtherKitWithoutSwitchingMatch() {
        player.setOp(true);
        player.addAttachment(plugin,"battleroyale.admin",true);
        var s = plugin.menus.settings();
        s.load();
        when(plugin.match.settings()).thenReturn(s);
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        int before = s.kit(false).level();
        plugin.menus.openMain(player);
        server.getScheduler().performTicks(2);
        click(14);
        server.getScheduler().performTicks(2);
        click(22);
        server.getScheduler().performTicks(2);
        click(13);
        server.getScheduler().performTicks(2);
        assertEquals(before,s.kit(false).level());
        assertEquals(before+1,s.kit(true).level());
        assertFalse(s.mode().soup());
    }

    @Test void swordGuardFrontOnceAndExpiry() {
        soup();
        var rules = new EquipmentRules(plugin.match);
        var sword = ItemStack.of(Material.IRON_SWORD);
        player.getInventory().setItemInMainHand(sword);
        var use = new PlayerInteractEvent(player,Action.RIGHT_CLICK_AIR,sword,null,
                org.bukkit.block.BlockFace.SELF,EquipmentSlot.HAND);
        rules.guard(use);
        var other = mock(Player.class);
        var hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getCause()).thenReturn(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        when(hit.getDamager()).thenReturn(other);
        when(hit.getEntity()).thenReturn(player);
        when(hit.getDamage()).thenReturn(8.0);
        var dir = player.getLocation().getDirection();
        when(other.getLocation()).thenReturn(player.getLocation().subtract(dir));
        rules.defend(hit);
        verify(hit,never()).setDamage(anyDouble());
        when(other.getLocation()).thenReturn(player.getLocation().add(dir));
        rules.defend(hit);
        rules.guard(use);
        rules.defend(hit);
        verify(hit,times(1)).setDamage(4.0);
        server.getScheduler().performTicks(10);
        rules.guard(use);
        server.getScheduler().performTicks(5);
        rules.defend(hit);
        verify(hit,times(1)).setDamage(4.0);
    }

    @Test void canEmptyBlockedOffhandWithoutPuttingSomethingIn() {
        soup();
        var rules = new EquipmentRules(plugin.match);
        var e = mock(InventoryClickEvent.class);
        when(e.getWhoClicked()).thenReturn(player);
        when(e.getSlot()).thenReturn(40);
        when(e.getClickedInventory()).thenReturn(player.getInventory());
        when(e.getCurrentItem()).thenReturn(ItemStack.of(Material.SHIELD));
        when(e.getAction()).thenReturn(InventoryAction.PICKUP_ALL);
        rules.click(e);
        verify(e,never()).setCancelled(true);
        when(e.getAction()).thenReturn(InventoryAction.SWAP_WITH_CURSOR);
        rules.click(e);
        verify(e).setCancelled(true);
    }

    private EntityDamageByEntityEvent guardedHit(EquipmentRules rules) {
        soup();
        server.getPluginManager().registerEvents(rules,plugin);
        use(ItemStack.of(Material.IRON_SWORD));
        var other = mock(Player.class);
        var hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getCause()).thenReturn(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        when(hit.getDamager()).thenReturn(other);
        when(hit.getEntity()).thenReturn(player);
        when(other.getLocation()).thenReturn(player.getLocation().add(player.getLocation().getDirection()));
        return hit;
    }

    @Test void blockHitSurvivesZeroDamage() {
        var rules = new EquipmentRules(plugin.match);
        var hit = guardedHit(rules);
        when(hit.getDamage()).thenReturn(0.0);
        rules.defend(hit);
        when(hit.getDamage()).thenReturn(8.0);
        rules.defend(hit);
        verify(hit).setDamage(4.0);
    }

    @Test void blockHitEndsOnWeaponSwitchWithoutRefreshingCooldown() {
        var rules = new EquipmentRules(plugin.match);
        var hit = guardedHit(rules);
        when(hit.getDamage()).thenReturn(8.0);
        for (int i : new int[]{0,1}) server.getPluginManager().callEvent(
                new org.bukkit.event.player.PlayerItemHeldEvent(player,i,1-i));
        use(ItemStack.of(Material.IRON_SWORD));
        rules.defend(hit);
        verify(hit,never()).setDamage(anyDouble());
    }

    @Test void soupKitOnlyCopiesLegacyOnce() {
        var settings = plugin.menus.settings();
        settings.load();
        settings.kit(false).setLevel(71);
        // Only remove the temporary MockBukkit file to simulate a server upgrade.
        assertTrue(new java.io.File(plugin.getDataFolder(),"kit-soup.yml").delete());
        settings.load();
        assertEquals(71,settings.kit(true).level());
        settings.kit(false).setLevel(2);
        settings.load();
        assertEquals(71,settings.kit(true).level());
    }

    @Test void kitEditorKeepsItsModeAcrossAdminSwitch() {
        var settings = plugin.menus.settings();
        settings.load();
        var editor = new kr.fhmc.battleroyale.gui.menu.KitItemEditor(plugin.menus,player,true);
        settings.selectSoup(true);
        plugin.menus.open(editor);
        server.getScheduler().performTicks(2);
        player.getOpenInventory().getTopInventory().setItem(27,ItemStack.of(Material.DIAMOND_SWORD));
        settings.selectSoup(false);
        server.getScheduler().performTicks(2);
        player.closeInventory();
        assertEquals(Material.DIAMOND_SWORD, settings.kit(true).items().get(0).getType());
        assertEquals(Material.ENCHANTING_TABLE, settings.kit(false).items().get(0).getType());
    }
    @Test void arenaFloorWallsAndSymmetryAcrossAllChunks() {
        var arena = new kr.fhmc.battleroyale.world.MushroomArena();
        var map = new Material[112][112][12];
        int[] origin = new int[2];
        var data = mock(org.bukkit.generator.ChunkGenerator.ChunkData.class, invocation -> {
            boolean single = invocation.getMethod().getName().equals("setBlock");
            int x = invocation.getArgument(0), y = invocation.getArgument(1), z = invocation.getArgument(2);
            int endX = single ? x+1 : invocation.getArgument(3);
            int endY = single ? y+1 : invocation.getArgument(4);
            int endZ = single ? z+1 : invocation.getArgument(5);
            assertTrue(x>=0 && endX<=16 && z>=0 && endZ<=16);
            for (int i=x; i<endX; i++) for (int j=z; j<endZ; j++) for (int h=y; h<endY; h++)
                map[origin[0]+i][origin[1]+j][h-62] = invocation.getArgument(single ? 3 : 6);
            return null;
        });
        var random = new java.util.Random(1);
        for (int x=-3; x<=3; x++) for (int z=-3; z<=3; z++) {
            origin[0] = (x+3)*16;
            origin[1] = (z+3)*16;
            arena.generateNoise(player.getWorld(),random,x,z,data);
        }
        for (int i=0; i<=96; i++) for (int j=0; j<=96; j++) {
            assertEquals(Material.BEDROCK,map[i][j][0]);
            assertNotNull(map[i][j][2]);
            assertArrayEquals(map[i][j],map[96-j][i]);
            if (i==0 || j==0 || i==96 || j==96) {
                for (int h=3; h<=8; h++) assertNotNull(map[i][j][h]);
            }
        }
        assertNull(map[48][48][3]);
        assertNull(map[48][48][4]);
    }
    @Test void blockMotionIsTemporary() { checkMotion(false); }
    @Test void blockMotionEndsWhenChangingSlot() { checkMotion(true); }

    private void checkMotion(boolean changeSlot) {
        soup();
        var rules = new EquipmentRules(plugin.match);
        var component = io.papermc.paper.datacomponent.DataComponentTypes.BLOCKS_ATTACKS;
        var sword = spy(ItemStack.of(Material.DIAMOND_SWORD));
        // MockBukkit의 인벤토리 복사는 데이터 구성 요소를 버리고 resetData는 미구현이다.
        doNothing().when(sword).resetData(component);
        var actor = mock(Player.class);
        var inv = mock(PlayerInventory.class);
        when(actor.getInventory()).thenReturn(inv);
        when(actor.getWorld()).thenReturn(player.getWorld());
        when(actor.getUniqueId()).thenReturn(player.getUniqueId());
        when(inv.getItemInMainHand()).thenReturn(sword);
        when(inv.getItem(0)).thenReturn(sword);
        rules.guard(new PlayerInteractEvent(actor,Action.RIGHT_CLICK_AIR,sword,null,org.bukkit.block.BlockFace.SELF,EquipmentSlot.HAND));
        verify(actor).startUsingItem(EquipmentSlot.HAND);
        when(actor.hasActiveItem()).thenReturn(true);
        when(actor.getActiveItemHand()).thenReturn(EquipmentSlot.HAND);
        assertTrue(sword.getData(component).damageReductions().isEmpty());
        if (changeSlot) {
            rules.changeSlot(new org.bukkit.event.player.PlayerItemHeldEvent(actor,0,1));
            verify(sword).resetData(component);
        }
        server.getScheduler().performTicks(5);
        verify(actor).clearActiveItem();
        verify(sword).resetData(component);
    }

    private Player poseChange(Material ceiling, boolean swimming) {
        return poseChange(ceiling, swimming, false);
    }

    private Player poseChange(Material ceiling, boolean swimming, boolean water) {
        soup();
        var actor = mock(Player.class);
        var world = mock(World.class);
        var feet = mock(org.bukkit.block.Block.class);
        var head = mock(org.bukkit.block.Block.class);
        var loc = new Location(world,0.5,65,0.5);
        when(actor.getWorld()).thenReturn(world);
        when(actor.isOnline()).thenReturn(true);
        when(actor.getPose()).thenReturn(org.bukkit.entity.Pose.SWIMMING);
        when(actor.isSwimming()).thenReturn(swimming);
        when(actor.isInWater()).thenReturn(water);
        when(actor.getLocation()).thenReturn(loc);
        when(world.getBlockAt(loc)).thenReturn(feet);
        when(feet.getRelative(org.bukkit.block.BlockFace.UP)).thenReturn(head);
        when(feet.getType()).thenReturn(Material.AIR);
        when(feet.isPassable()).thenReturn(true);
        when(head.getWorld()).thenReturn(world);
        when(head.getY()).thenReturn(66);
        when(head.getType()).thenReturn(ceiling);
        when(head.isPassable()).thenReturn(ceiling.isAir());
        when(world.isChunkLoaded(0,0)).thenReturn(true);
        var border = mock(WorldBorder.class);
        when(world.getWorldBorder()).thenReturn(border);
        when(border.isInside(any(Location.class))).thenReturn(true);
        var next = mock(org.bukkit.block.Block.class);
        var stone = mock(org.bukkit.block.Block.class);
        when(stone.getType()).thenReturn(Material.STONE);
        when(next.getType()).thenReturn(Material.AIR);
        when(next.getRelative(org.bukkit.block.BlockFace.DOWN)).thenReturn(stone);
        when(next.getRelative(org.bukkit.block.BlockFace.UP)).thenReturn(next);
        when(feet.getRelative(org.bukkit.block.BlockFace.EAST)).thenReturn(next);
        when(feet.getRelative(org.bukkit.block.BlockFace.SOUTH)).thenReturn(next);
        when(actor.teleport(any(Location.class))).thenReturn(true);
        server.getPluginManager().registerEvents(new kr.fhmc.battleroyale.listener.SoupListener(plugin.match),plugin);
        server.getPluginManager().callEvent(new org.bukkit.event.entity.EntityPoseChangeEvent(actor,org.bukkit.entity.Pose.SWIMMING));
        server.getScheduler().performTicks(1);
        return actor;
    }

    @Test void crawlInPlaceStopsWithoutMovement() {
        var p = poseChange(Material.AIR,false);
        verify(p).setPose(org.bukkit.entity.Pose.STANDING,false);
        verify(p,never()).teleport(any(Location.class));
    }
    @Test void crawlForcedByPistonFindsAdjacentExit() {
        var p = poseChange(Material.STONE,false);
        verify(p).teleport(any(Location.class));
        verify(p).setPose(org.bukkit.entity.Pose.STANDING,false);
    }
    @Test void crawlPoseLeavesSwimmersAlone() {
        var p = poseChange(Material.STONE,true);
        verify(p,never()).teleport(any(Location.class));
        verify(p,never()).setPose(any(),anyBoolean());
    }
    @Test void crawlPoseTreeOverlapIsAllowed() {
        var p = poseChange(Material.OAK_LEAVES,false);
        verify(p,never()).teleport(any(Location.class));
        verify(p,never()).setPose(any(),anyBoolean());
    }
    @Test void crawlPoseDisabledDoesNotInterfere() {
        plugin.getConfig().set("rules.soup.no_crawl",false);
        var p = poseChange(Material.STONE,false);
        verify(p,never()).teleport(any(Location.class));
    }

    @Test void obsidianDoesNotTeleportOutOfTrap() {
        var p = poseChange(Material.OBSIDIAN,false);
        verify(p,never()).teleport(any(Location.class));
        verify(p).setPose(org.bukkit.entity.Pose.STANDING,true);
    }

    private Player formObsidian(double x) {
        soup();
        var world = mock(World.class);
        var actor = mock(Player.class);
        var rock = mock(org.bukkit.block.Block.class);
        var state = mock(org.bukkit.block.BlockState.class);
        when(actor.getWorld()).thenReturn(world);
        when(actor.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
        when(actor.isOnline()).thenReturn(true);
        when(actor.isInWater()).thenReturn(true);
        when(actor.getPose()).thenReturn(org.bukkit.entity.Pose.SWIMMING);
        when(actor.getLocation()).thenReturn(new Location(world,x,65,.5));
        when(rock.getWorld()).thenReturn(world);
        when(rock.getType()).thenReturn(Material.OBSIDIAN);
        when(rock.getY()).thenReturn(66);
        when(rock.getLocation()).thenReturn(new Location(world,0,66,0));
        when(world.isChunkLoaded(0,0)).thenReturn(true);
        when(world.getBlockAt(0,66,0)).thenReturn(rock);
        when(world.getNearbyPlayers(any(Location.class),anyDouble())).thenReturn(java.util.List.of(actor));
        when(state.getType()).thenReturn(Material.OBSIDIAN);
        server.getPluginManager().registerEvents(new kr.fhmc.battleroyale.listener.SoupListener(plugin.match),plugin);
        server.getPluginManager().callEvent(new org.bukkit.event.block.BlockFormEvent(rock,state));
        server.getScheduler().performTicks(2);
        return actor;
    }

    @Test void obsidianFormsWithWaterAtFeetAndReleasesOnBreak() {
        var p = formObsidian(.5);
        verify(p).setPose(org.bukkit.entity.Pose.STANDING,true);
        verify(p,never()).teleport(any(Location.class));
        verify(p,never()).unsetFixedPose();
        var rock = p.getWorld().getBlockAt(0,66,0);
        when(rock.getType()).thenReturn(Material.AIR);
        server.getScheduler().performTicks(2);
        verify(p).unsetFixedPose();
    }

    @Test void obsidianLeavesNearbySwimmerAlone() {
        var p = formObsidian(1.4);
        verify(p,never()).setPose(any(),anyBoolean());
        verify(p,never()).teleport(any(Location.class));
    }

    @Test void obsidianReleasesWhenMovingIntoWater() {
        var p = formObsidian(1.1);
        verify(p).setPose(org.bukkit.entity.Pose.STANDING,true);
        var outside = new Location(p.getWorld(),1.6,65,.5);
        when(p.getLocation()).thenReturn(outside);
        when(p.isSwimming()).thenReturn(true);
        server.getScheduler().performTicks(2);
        verify(p).unsetFixedPose();
        verify(p,never()).teleport(any(Location.class));
    }
    @Test void existingObsidianAboveWaterDoesNotLockPose() {
        var p = poseChange(Material.OBSIDIAN,false,true);
        verify(p,never()).setPose(any(),anyBoolean());
        verify(p,never()).teleport(any(Location.class));
    }

    @Test void obsidianRuleDisabled() {
        plugin.getConfig().set("rules.soup.no_crawl",false);
        var p = formObsidian(.5);
        verify(p,never()).setPose(any(),anyBoolean());
    }

    @Test void obsidianDoesNotCarryOverToNextRound() {
        var p = formObsidian(.5);
        when(plugin.match.state()).thenReturn(GameState.END);
        server.getScheduler().performTicks(2);
        verify(p).unsetFixedPose();
    }
    @Test void trapStopsFloorAndLowPassageButAllowsOpenSide() {
        var p = formObsidian(.5);
        var world = p.getWorld();
        when(world.getMaxHeight()).thenReturn(320);
        var air = mock(org.bukkit.block.Block.class);
        when(air.isPassable()).thenReturn(true);
        var solid = mock(org.bukkit.block.Block.class);
        var shape = mock(org.bukkit.util.VoxelShape.class);
        when(solid.getCollisionShape()).thenReturn(shape);
        when(shape.getBoundingBoxes()).thenReturn(java.util.List.of(new org.bukkit.util.BoundingBox(0,0,0,1,1,1)));
        for(int x=0;x<3;x++) for(int y=62;y<=66;y++)
            if(x!=0 || y!=66) when(world.getBlockAt(x,y,0)).thenReturn(y==64?solid:air);
        when(world.getBlockAt(1,66,0)).thenReturn(solid);
        for (var to : java.util.List.of(new Location(world,.5,63,.5),new Location(world,2.5,65,.5))) {
            var move = new org.bukkit.event.player.PlayerMoveEvent(p,p.getLocation(),to);
            server.getPluginManager().callEvent(move);
            assertEquals(p.getLocation(),move.getTo());
        }
        when(world.getBlockAt(1,66,0)).thenReturn(air);
        var open = new Location(world,1.5,65,.5);
        var move = new org.bukkit.event.player.PlayerMoveEvent(p,p.getLocation(),open);
        server.getPluginManager().callEvent(move);
        assertEquals(open,move.getTo());
    }

    @Test void separateProfilesAndSurvivalSettingsPersist() {
        var s = plugin.menus.settings();
        s.load();
        when(plugin.match.settings()).thenReturn(s);
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        var original = plugin.crafting.store();
        s.setMapSize(800);
        s.setTeamCount(4);
        s.supply().setPicks(3);
        s.option("allow_draw",false);
        assertEquals(0,RoundConfig.of(s).killSeconds());
        s.selectSoup(true);
        assertNotSame(original,plugin.crafting.store());
        assertTrue(s.mode().killRace());
        s.setMapSize(600);
        s.setTeamCount(6);
        s.supply().setPicks(9);
        s.option("seconds",555);
        s.option("allow_draw",false);
        var round = RoundConfig.of(s);
        assertTrue(round.mode().on(Flag.BORDER));
        assertFalse(round.mode().on(Flag.RESPAWN));
        assertFalse(round.mode().instantRespawn());
        assertEquals(1,round.borderPhases().getLast().targetSize());
        assertEquals(0,round.killSeconds());
        s.option("allow_draw",true);
        assertEquals(555,RoundConfig.of(s).killSeconds());
        assertTrue(s.mode().instantRespawn());
        s.selectSoup(false);
        s.load();
        assertSame(original,plugin.crafting.store());
        assertEquals(800,s.mapSize());
        assertEquals(4,s.teamCount());
        assertEquals(3,s.supply().picks());
        assertTrue(s.mode().survival());
        s.selectSoup(true);
        assertEquals(600,s.mapSize());
        assertEquals(6,s.teamCount());
        assertEquals(9,s.supply().picks());
        assertTrue(s.mode().killRace());
    }

    @Test void arenaPickerInMapMenuPersistsWithoutChangingBattleMap() {
        player.setOp(true);
        player.addAttachment(plugin,"battleroyale.admin",true);
        var s=plugin.menus.settings();
        s.load();
        when(plugin.match.settings()).thenReturn(s);
        when(plugin.match.state()).thenReturn(GameState.LOBBY);
        when(plugin.match.modifiers()).thenReturn(new kr.fhmc.battleroyale.modifier.ModifierManager(plugin,plugin.match));
        s.setMapSize(800);
        plugin.menus.openMain(player);
        server.getScheduler().performTicks(2);
        click(12);
        server.getScheduler().performTicks(2);
        assertEquals(Material.MUSHROOM_STEW,player.getOpenInventory().getTopInventory().getItem(4).getType());
        click(4);
        server.getScheduler().performTicks(2);
        click(19);
        server.getScheduler().performTicks(2);
        assertTrue(s.mode().soup());
        click(36);
        server.getScheduler().performTicks(2);
        click(12);
        server.getScheduler().performTicks(2);
        var maps=player.getOpenInventory().getTopInventory();
        assertEquals(Material.FILLED_MAP,maps.getItem(4).getType());
        click(4);
        server.getScheduler().performTicks(2);
        assertEquals(Material.RED_MUSHROOM_BLOCK,maps.getItem(10).getType());
        assertEquals(Material.BARRIER,maps.getItem(12).getType());
        s.load();
        assertTrue(RoundConfig.of(s).mode().arena());
        assertEquals(96,RoundConfig.of(s).borderStartSize());
        var arena = mock(World.class);
        var border = mock(WorldBorder.class);
        when(arena.getWorldBorder()).thenReturn(border);
        try (var creation = mockConstruction(WorldCreator.class,
                withSettings().defaultAnswer(RETURNS_SELF),
                (builder, context) -> when(builder.createWorld()).thenReturn(arena))) {
            var manager = new GameWorldManager(plugin);
            assertSame(arena,manager.create(s,RoundConfig.of(s).mode()));
            var builder = creation.constructed().getFirst();
            verify(builder).generator(isA(kr.fhmc.battleroyale.world.MushroomArena.class));
            verify(builder).generateStructures(false);
            verify(border).setSize(96);
        }
        s.selectSoup(false);
        assertFalse(s.mode().arena());
        assertEquals(800,s.mapSize());
        s.selectSoup(true);
        assertTrue(s.mode().arena());
        click(4);
        server.getScheduler().performTicks(2);
        assertFalse(s.mode().arena());
        assertEquals(Material.WHEAT_SEEDS,maps.getItem(10).getType());
    }

    @Test void survivalSkipsImpossibleStagesAndKeepsSavedSchedule() {
        var s=plugin.menus.settings();
        s.load();
        s.selectSoup(true);
        s.option("arena",true);
        s.option("allow_draw",false);
        var saved=s.borderPhases();
        var round=RoundConfig.of(s);
        var schedule=new kr.fhmc.battleroyale.border.BorderSchedule(round.borderStartSize(),round.borderPhases());
        assertEquals(90,schedule.stepAt(0).secondsLeft());
        assertEquals(30,schedule.stepAt(90).toSize());
        assertEquals(240,schedule.totalSeconds());
        assertEquals(1,schedule.finalSize());
        assertEquals(saved,s.borderPhases());
        s.option("arena",false);
        assertEquals(600,RoundConfig.of(s).borderPhases().getFirst().targetSize());
    }
}
