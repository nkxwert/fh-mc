package kr.fhmc.battleroyale.craft;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.*;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.*;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class Crafting implements Listener {
    private final BattleRoyalePlugin plugin;
    private final GameManager game;
    private final RoundLedger ledger = new RoundLedger();
    private final Map<NamespacedKey, Formula> registered = new LinkedHashMap<>();
    private final Map<Formula, ItemStack> results = new HashMap<>();
    private final Map<Material, ItemStack> plain = new EnumMap<>(Material.class);
    private final Map<UUID, Set<String>> pending = new HashMap<>();
    private final NamespacedKey guide;
    private MenuManager menus;
    private RecipeStore store;

    RecipeStore store() { return store; }

    void install(List<Formula> entries) {
        disable();
        for (Formula f : entries) if (f.enabled()) register(f);
    }

    public Crafting(GameManager game) {
        this.game = game;
        plugin = game.plugin();
        guide = new NamespacedKey(plugin, "craft_guide");
    }

    public void enable(MenuManager menus) {
        this.menus = menus;
        File file = new File(plugin.getDataFolder(), "recipes.yml");
        if (!file.exists()) plugin.saveResource("recipes.yml", false);
        try {
            store = new RecipeStore(file.toPath());
            install(store.entries());
        } catch (Exception ex) {
            store = null;
            disable();
            plugin.getLogger().severe("조합법 등록 실패: " + ex);
            return;
        }
        plugin.getLogger().info("커스텀 조합법 " + registered.size() + "개 등록");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register(Commands.literal("조합법")
                .executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player p)
                        menus.open(new Guide(p, 0));
                    return 1;
                })
                .then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player p) {
                        String token = StringArgumentType.getString(ctx, "id");
                        for (Formula f : registered.values()) {
                            if (ledger.token(f).equals(token)) {
                                make(p, f);
                                return 1;
                            }
                        }
                        p.sendMessage(text("지난 경기의 추천입니다. /조합법 을 열어 주세요.", RED));
                    }
                    return 0;
                })).build(), "조합법 도감 열기", List.of("recipesbr")));
    }

    static ItemStack result(Formula f) {
        ItemStack out = f.output().isEmpty() ? ItemStack.of(Material.valueOf(f.result()), f.amount())
                : ItemStack.deserializeBytes(Base64.getDecoder().decode(f.output())).asQuantity(f.amount());
        if (!out.getType().name().equals(f.result())) throw new IllegalArgumentException("결과물 불일치");
        if (f.amount() > out.getMaxStackSize()) throw new IllegalArgumentException(f.id());
        if (f.enchant() != null) {
            Enchantment enchant = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(NamespacedKey.minecraft(f.enchant()));
            if (enchant == null || !enchant.canEnchantItem(out) || f.level() > enchant.getMaxLevel())
                throw new IllegalArgumentException("마법 부여 오류: " + f.id());
            out.addEnchantment(enchant, f.level());
            out.editMeta(meta -> meta.displayName(text(f.name(), AQUA)));
        }
        return out;
    }

    private void register(Formula f) {
        ItemStack out = result(f);
        NamespacedKey key = new NamespacedKey(plugin, "craft_" + f.id());
        CraftingRecipe recipe;
        if (f.grid().isEmpty()) {
            ShapelessRecipe free = new ShapelessRecipe(key, out);
            f.needs().forEach((type, n) -> {
                ItemStack item = plain.computeIfAbsent(Material.valueOf(type), ItemStack::of);
                for (int i = 0; i < n; i++) free.addIngredient(RecipeChoice.exactChoice(item));
            });
            recipe = free;
        } else {
            ShapedRecipe shaped = new ShapedRecipe(key, out).shape(Formula.pattern(f.grid()));
            for (int i = 0; i < 9; i++) {
                String name = f.grid().get(i);
                if (!name.isEmpty()) shaped.setIngredient((char) ('A' + i),
                        RecipeChoice.exactChoice(plain.computeIfAbsent(Material.valueOf(name), ItemStack::of)));
            }
            recipe = shaped;
        }
        if (!Bukkit.addRecipe(recipe)) throw new IllegalArgumentException("등록 실패: " + f.id());
        registered.put(key, f);
        results.put(f, out);
    }

    public void disable() {
        registered.keySet().forEach(Bukkit::removeRecipe);
        registered.clear();
        results.clear();
        plain.clear();
        reset();
    }

    public void reset() {
        ledger.reset();
        pending.clear();
    }

    private boolean active(Player p) {
        return p.isOnline() && !p.isDead() && p.getGameMode() == GameMode.SURVIVAL
                && game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld())
                && !game.isPaused() && !game.isFrozen(p.getUniqueId());
    }

    public void give(Player p) {
        if (registered.isEmpty() || !game.isAliveParticipant(p)) return;
        ItemStack book = ItemStack.of(Material.BOOK);
        book.editMeta(meta -> {
            meta.displayName(text("조합법 도감", GOLD));
            meta.lore(List.of(text("우클릭으로 열기 • /조합법", YELLOW)));
            meta.getPersistentDataContainer().set(guide, PersistentDataType.BYTE, (byte) 1);
        });
        if (!p.getInventory().addItem(book).isEmpty())
            p.sendMessage(text("가방이 가득 찼습니다. /조합법 으로 도감을 여세요.", YELLOW));
    }

    @EventHandler
    public void open(PlayerInteractEvent e) {
        if ((e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK)
                && e.getItem() != null && e.getItem().getPersistentDataContainer().has(guide, PersistentDataType.BYTE)) {
            e.setCancelled(true);
            menus.open(new Guide(e.getPlayer(), 0));
        }
    }

    private Formula find(Recipe recipe) {
        return recipe instanceof Keyed k ? registered.get(k.getKey()) : null;
    }

    @EventHandler
    public void preview(PrepareItemCraftEvent e) {
        Formula f = find(e.getRecipe());
        if (f != null && (!(e.getView().getPlayer() instanceof Player p)
                || !active(p) || !f.available(game.state().name()) || ledger.left(p.getUniqueId(), f) <= 0))
            e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void table(CraftItemEvent e) {
        Formula f = find(e.getRecipe());
        if (f == null) return;
        if (!(e.getWhoClicked() instanceof Player p) || !active(p) || !f.available(game.state().name())
                || (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT)
                || e.getAction() != InventoryAction.PICKUP_ALL
                || !results.get(f).equals(e.getCurrentItem()) || !ledger.use(p.getUniqueId(), f)) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage(text("한도와 경기 상태를 확인하고 빈 커서로 한 번씩 제작하세요.", RED));
        }
    }

    @EventHandler
    public void automatic(CrafterCraftEvent e) {
        if (find(e.getRecipe()) != null) e.setCancelled(true);
    }

    private String ingredient(ItemStack item) {
        return item != null && plain.containsKey(item.getType()) && item.isSimilar(plain.get(item.getType())) ? item.getType().name() : "";
    }

    private Map<String, Integer> stock(Player p) {
        Map<String, Integer> map = new HashMap<>();
        for (ItemStack item : p.getInventory().getStorageContents()) {
            String type = ingredient(item);
            if (!type.isEmpty()) map.merge(type, item.getAmount(), Integer::sum);
        }
        return map;
    }

    private void make(Player p, Formula f) {
        if (!active(p) || !results.containsKey(f) || !f.available(game.state().name()) || ledger.left(p.getUniqueId(), f) <= 0) {
            p.sendMessage(text("현재 제작할 수 없거나 제작 한도를 모두 사용했습니다.", RED));
            return;
        }
        ItemStack[] items = p.getInventory().getStorageContents();
        ItemStack out = results.get(f);
        List<Pack.Slot> slots = Arrays.stream(items).map(item -> new Pack.Slot(
                ingredient(item), item == null ? 0 : item.getAmount(), out.isSimilar(item))).toList();
        Pack.Slot[] after = Pack.plan(slots, f, out.getMaxStackSize());
        if (after == null) {
            p.sendMessage(text("일반 재료 또는 가방 공간이 부족합니다.", RED));
            return;
        }
        for (int i = 0; i < items.length; i++) {
            if (after[i] == slots.get(i)) continue;
            items[i] = after[i].size() == 0 ? null :
                    (after[i].stackable() ? out : items[i]).asQuantity(after[i].size());
        }
        p.getInventory().setStorageContents(items);
        ledger.use(p.getUniqueId(), f);
        p.sendMessage(text(f.name() + " 제작 완료 • 남은 횟수 " + ledger.left(p.getUniqueId(), f), GREEN));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !active(p)) return;
        String type = ingredient(e.getItem().getItemStack());
        if (type.isEmpty()) return;
        UUID id = p.getUniqueId();
        Set<String> batch = pending.computeIfAbsent(id, k -> new HashSet<>());
        if (!batch.add(type) || batch.size() > 1) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!pending.remove(id, batch) || !active(p)) return;
            Map<String, Integer> stock = stock(p);
            registered.values().stream()
                    .filter(f -> f.available(game.state().name()))
                    .filter(f -> f.needs().keySet().stream().anyMatch(t -> batch.contains(t) && stock.containsKey(t)))
                    .sorted(Comparator.comparingInt(f -> f.missing(stock)))
                    .filter(f -> ledger.suggest(id, f, f.missing(stock) == 0, Bukkit.getCurrentTick()))
                    .limit(3).forEach(f -> {
                        boolean ready = f.missing(stock) == 0;
                        p.sendMessage(text("[추천] ", GOLD).append(text(f.name() + " ", WHITE))
                                .append(text(ready ? "[바로 제작]" : "[도감 • " + f.missing(stock) + "개 부족]",
                                        ready ? GREEN : YELLOW)
                                        .hoverEvent(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), details(f, stock)))
                                        .clickEvent(ClickEvent.runCommand(ready ? "/조합법 " + ledger.token(f) : "/조합법"))));
                    });
        });
    }

    private List<Component> details(Formula f, Map<String, Integer> stock) {
        List<Component> lines = new ArrayList<>();
        for (var entry : f.needs().entrySet()) {
            int count = stock.getOrDefault(entry.getKey(), 0);

            lines.add(Component.translatable(Material.valueOf(entry.getKey()).translationKey())
                    .append(text(" " + count + "/" + entry.getValue()))
                    .color(count >= entry.getValue() ? GREEN : RED));
        }
        return lines;
    }

    private final class Guide extends Menu {
        private final int page;
        Guide(Player p, int page) {
            super(Crafting.this.menus, p);
            this.page = page;
        }
        protected int rows() { return 4; }
        protected String title() { return "<gold>조합법 도감 • " + (page + 1); }

        protected void draw() {
            var stock = stock(viewer);
            int slot = 0;
            for (Formula f : registered.values().stream().skip(page * 27L).limit(27).toList()) {
                ItemStack icon = results.get(f).clone();
                int left = ledger.left(viewer.getUniqueId(), f);
                icon.editMeta(meta -> {
                    meta.displayName(text(f.name(), GOLD));
                    var lore = new ArrayList<Component>();
                    lore.add(Component.translatable(icon.getType().translationKey()).append(text(" × " + f.amount())));
                    lore.addAll(details(f, stock));
                    lore.add(text("남은 횟수 " + left + "/" + f.limit(), YELLOW));
                    lore.add(text(f.category() + " • " + RecipeMenu.phaseName(f.phase()), AQUA));
                    if (!f.description().isBlank()) lore.add(text(f.description(), WHITE));
                    if (!f.grid().isEmpty()) {
                        for (int y = 0; y < 3; y++) {
                            Component line = Component.empty();
                            for (String type : f.grid().subList(y * 3, y * 3 + 3))
                                line = line.append(type.isEmpty() ? text("□") : Component.translatable(Material.valueOf(type).translationKey()))
                                        .append(text("  "));
                            lore.add(line);
                        }
                    }
                    lore.add(text((f.grid().isEmpty() ? "순서 자유" : "모양 고정") + " • 좌클릭 제작",
                            left > 0 && f.missing(stock) == 0 && f.available(game.state().name()) ? GREEN : GRAY));
                    meta.lore(lore);
                });
                set(slot++, icon, click -> {
                    if (click == ClickType.LEFT) {
                        make(viewer, f);
                        refreshSoon();
                    }
                });
            }
            if (page > 0) set(27, ItemStack.of(Material.ARROW), c -> menus.open(new Guide(viewer, page - 1)));
            closeButton(31);
            if ((page + 1) * 27 < registered.size())
                set(35, ItemStack.of(Material.ARROW), c -> menus.open(new Guide(viewer, page + 1)));
        }
    }
}
