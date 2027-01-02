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
import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.config.ModeRules.Flag;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class Crafting implements Listener {
    private final BattleRoyalePlugin plugin;
    private final GameManager game;
    private final AbilityListener abilities;
    private final RoundLedger ledger = new RoundLedger();
    private final Map<NamespacedKey, Formula> registered = new LinkedHashMap<>();
    private final Map<Formula, ItemStack> results = new HashMap<>();
    private final Map<Material, ItemStack> plain = new EnumMap<>(Material.class);
    private final Map<UUID, Set<String>> pending = new HashMap<>();
    private final NamespacedKey guide;
    private final Map<Formula,Flag> mixes=new HashMap<>();
    private static final NamespacedKey VANILLA_STEW=NamespacedKey.minecraft("mushroom_stew");

    private void mix(Flag flag,String... types) {
        Map<String,Integer> ingredients=new LinkedHashMap<>();
        ingredients.put("BOWL",1);
        for(String type:types) ingredients.put(type,1);
        Formula f=new Formula("builtin_soup_"+flag.key(),"수프 · "+flag.label,Integer.MAX_VALUE,
                "MUSHROOM_STEW",1,ingredients,null,0,true,"ALL","수프","그릇과 재료를 순서 없이 조합",
                List.of(),"",List.of());
        mixes.put(f,flag);
        if(flag==Flag.VANILLA) {
            ingredients.keySet().forEach(t->plain.computeIfAbsent(Material.valueOf(t),ItemStack::of));
            registered.put(VANILLA_STEW,f);
            results.put(f,result(f));
        } else register(f);
    }

    private ModeRules visibleMode;
    private List<Formula> visibleRecipes = List.of();

    private boolean allowed(Formula f) {
        return allowed(f, game.round().mode());
    }

    private boolean allowed(Formula f, ModeRules mode) {
        Flag flag=mixes.get(f);
        if(flag==null) return mode.on(Flag.CUSTOM);
        return mode.on(flag) && (flag==Flag.VANILLA ? mode.soup() || mode.on(Flag.MIX) : mode.on(Flag.MIX));
    }

    private List<Formula> visible() {
        ModeRules mode = game.round().mode();
        if (!mode.equals(visibleMode)) {
            visibleRecipes = registered.values().stream().filter(f -> allowed(f, mode)).toList();
            visibleMode = mode;
        }
        return visibleRecipes;
    }

    private boolean vanillaBlocked(Recipe recipe,Player player) {
        return recipe instanceof Keyed key && VANILLA_STEW.equals(key.getKey())
                && game.state().isRunning() && game.worlds().isGameWorld(player.getWorld())
                && !game.round().mode().on(Flag.VANILLA);
    }
    private MenuManager menus;
    private RecipeStore store, battleStore, soupStore;

    public void selectRecipes(boolean soup) {
        RecipeStore next = soup ? soupStore : battleStore;
        if (next == null || next == store) return;
        RecipeStore old = store;
        try {
            install(next.entries());
            store = next;
        } catch (RuntimeException failure) {
            install(old.entries());
            throw failure;
        }
    }

    RecipeStore store() { return store; }

    void install(List<Formula> entries) {
        disable();
        for (Formula f : entries) if (f.enabled()) register(f);
        mix(Flag.VANILLA,"RED_MUSHROOM","BROWN_MUSHROOM");
        mix(Flag.CACTUS,"CACTUS");
        mix(Flag.COCOA,"COCOA_BEANS");
        mix(Flag.POPPY,"POPPY");
        mix(Flag.DANDELION,"DANDELION");
        mix(Flag.BOTH,"POPPY","DANDELION");
    }

    public Crafting(GameManager game) {
        this.game = game;
        abilities = new AbilityListener(game, this);
        plugin = game.plugin();
        guide = new NamespacedKey(plugin, "craft_guide");
    }

    public void enable(MenuManager menus) {
        this.menus = menus;
        File file = new File(plugin.getDataFolder(), "recipes.yml");
        boolean fresh = !file.exists();
        if (fresh) plugin.saveResource("recipes.yml", false);
        try {
            store = new RecipeStore(file.toPath());
            try (var resource = Objects.requireNonNull(plugin.getResource("special-recipes.yml"))) {
                var skipped = store.addSpecials(new String(resource.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8),
                        fresh, this::install);
                if (!skipped.isEmpty()) plugin.getLogger().warning("기존 ID 또는 재료와 겹쳐 생략한 특수 조합법: " + skipped);
            } catch (Exception upgrade) {
                plugin.getLogger().warning("특수 조합법 업데이트 실패. 현재 설정을 사용합니다. " + upgrade);
                install(store.entries());
            }
        } catch (Exception ex) {
            store = null;
            disable();
            plugin.getLogger().severe("조합법 등록 실패: " + ex);
            return;
        }
        battleStore = store;
        try {
            var path = file.toPath().resolveSibling("recipes-soup.yml");
            if (!java.nio.file.Files.exists(path)) java.nio.file.Files.copy(file.toPath(), path);
            soupStore = new RecipeStore(path);
            Runnable sync = () -> {
                if (game.state() == kr.fhmc.battleroyale.game.GameState.LOBBY && !game.isLoading())
                    selectRecipes(menus.settings().mode().soup());
            };
            menus.settings().addChangeListener(sync);
            sync.run();
        } catch (Exception ex) {
            plugin.getLogger().severe("Soup PvP 조합법 초기화 실패: " + ex);
        }
        plugin.getLogger().info("커스텀 조합법 " + registered.size() + "개 등록");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getPluginManager().registerEvents(abilities, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, abilities::tick, 1L, 1L);
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register(Commands.literal("조합법")
                .executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player p)
                        menus.open(new Guide(p, 0));
                    return 1;
                })
                .then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player p)
                        return follow(p, StringArgumentType.getString(ctx, "id"));
                    return 0;
                })).build(), "조합법 도감 열기", List.of("recipesbr")));
    }

    int follow(Player p, String token) {
        for (Formula f : visible()) {
            if (("view_" + ledger.token(f)).equals(token)) {
                Guide guide = new Guide(p, 0);
                guide.detail = f;
                menus.open(guide);
                return 1;
            }
            if (ledger.token(f).equals(token)) {
                make(p, f);
                return 1;
            }
        }
        p.sendMessage(text("지난 경기의 추천입니다. /조합법 을 열어 주세요.", RED));
        return 0;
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
        abilities.decorate(f, out);
        NamespacedKey key = new NamespacedKey(plugin, (mixes.containsKey(f)?"mix_":"craft_") + f.id());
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
        visibleMode = null;
        visibleRecipes = List.of();
        mixes.clear();
        registered.remove(VANILLA_STEW);
        registered.keySet().forEach(Bukkit::removeRecipe);
        registered.clear();
        results.clear();
        plain.clear();
        abilities.clear();
        reset();
    }

    public void reset() {
        abilities.reset();
        ledger.reset();
        pending.clear();
    }

    boolean marked(ItemStack item) { return abilities.marked(item); }

    boolean active(Player p) {
        return p.isOnline() && !p.isDead() && p.getGameMode() == GameMode.SURVIVAL
                && game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld())
                && !game.isPaused() && !game.isFrozen(p.getUniqueId());
    }

    public void give(Player p) {
        if (!game.isAliveParticipant(p) || !game.round().mode().on(Flag.RECIPE_BOOK) || visible().isEmpty()) return;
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
        return recipe instanceof Keyed k && !VANILLA_STEW.equals(k.getKey()) ? registered.get(k.getKey()) : null;
    }

    private boolean canCraft(Player p, Formula f) {
        return active(p) && allowed(f) && results.containsKey(f) && f.available(game.state().name())
                && ledger.left(p.getUniqueId(), f) > 0;
    }

    @EventHandler
    public void preview(PrepareItemCraftEvent e) {
        Formula f = find(e.getRecipe());
        if (e.getView().getPlayer() instanceof Player player && vanillaBlocked(e.getRecipe(),player))
            e.getInventory().setResult(null);
        if (f != null && (!(e.getView().getPlayer() instanceof Player p) || !canCraft(p, f)))
            e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void table(CraftItemEvent e) {
        Formula f = find(e.getRecipe());
        if(e.getWhoClicked() instanceof Player player && vanillaBlocked(e.getRecipe(),player)) e.setCancelled(true);
        if (f == null) return;
        if (mixes.containsKey(f)) {
            if (!(e.getWhoClicked() instanceof Player p) || !canCraft(p,f)) e.setCancelled(true);
            return;
        }
        if (!(e.getWhoClicked() instanceof Player p) || !canCraft(p, f)
                || (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT)
                || e.getAction() != InventoryAction.PICKUP_ALL
                || !results.get(f).equals(e.getCurrentItem())) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage(text("한도와 경기 상태를 확인하고 빈 커서로 한 번씩 제작하세요.", RED));
        }
    }

    /** 다른 리스너가 제작을 취소하면 횟수도 차감하지 않습니다. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordTableCraft(CraftItemEvent e) {
        Formula f = find(e.getRecipe());
        if (f != null) ledger.use(e.getWhoClicked().getUniqueId(), f);
    }

    @EventHandler
    public void automatic(CrafterCraftEvent e) {
        if (find(e.getRecipe()) != null || (e.getRecipe() instanceof Keyed key && VANILLA_STEW.equals(key.getKey())
                && game.state().isRunning() && game.worlds().isGameWorld(e.getBlock().getWorld())
                && !game.round().mode().on(Flag.VANILLA))) e.setCancelled(true);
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
        if (!canCraft(p, f)) {
            p.sendMessage(text("현재 제작할 수 없거나 제작 한도를 모두 사용했습니다.", RED));
            return;
        }
        ItemStack[] items = p.getInventory().getStorageContents();
        ItemStack out = results.get(f);
        List<Pack.Slot> slots = slots(items, out);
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
        p.sendMessage(text(mixes.containsKey(f)?f.name()+" 제작 완료":f.name() + " 제작 완료 • 남은 횟수 " + ledger.left(p.getUniqueId(), f), GREEN));
    }

    @EventHandler(ignoreCancelled = true)
    public void discovery(org.bukkit.event.player.PlayerRecipeDiscoverEvent event) {
        Player p = event.getPlayer();
        if (game.isAliveParticipant(p) && game.worlds().isGameWorld(p.getWorld())
                && !game.round().mode().on(Flag.RECIPE_TOAST)) {
            event.shouldShowNotification(false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !active(p) || !game.round().mode().on(Flag.RECIPE_CHAT)) return;
        String type = ingredient(e.getItem().getItemStack());
        if (type.isEmpty()) return;
        UUID id = p.getUniqueId();
        Set<String> batch = pending.computeIfAbsent(id, k -> new HashSet<>());
        if (!batch.add(type) || batch.size() > 1) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (pending.get(id) != batch) return;
            pending.remove(id);
            if (!active(p) || !game.round().mode().on(Flag.RECIPE_CHAT)) return;
            Map<String, Integer> stock = stock(p);
            ItemStack[] items = p.getInventory().getStorageContents();
            record Hint(Formula recipe, int missing, boolean ready) {}
            visible().stream()
                    .filter(f -> f.available(game.state().name()))
                    .filter(f -> f.needs().keySet().stream().anyMatch(t -> batch.contains(t) && stock.containsKey(t)))
                    .map(f -> {
                        int missing = f.missing(stock);
                        return new Hint(f, missing, missing == 0 && fits(items, f));
                    })
                    .sorted(Comparator.comparingInt(h -> h.ready() ? -1 : h.missing()))
                    .filter(h -> ledger.suggest(id, h.recipe(), h.ready(), Bukkit.getCurrentTick()))
                    .limit(3).forEach(h -> {
                        Formula f = h.recipe();
                        boolean ready = h.ready();
                        p.sendMessage(text("[추천] ", GOLD).append(text(f.name() + " ", WHITE))
                                .append(text(ready ? "[바로 제작]" : h.missing() == 0 ? "[도감 • 공간 부족]" : "[도감 • " + h.missing() + "개 부족]",
                                        ready ? GREEN : YELLOW)
                                        .hoverEvent(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), details(f, stock)))
                                        .clickEvent(ClickEvent.runCommand("/조합법 " + (ready ? "" : "view_") + ledger.token(f)))));
                    });
        });
    }

    private List<Pack.Slot> slots(ItemStack[] items, ItemStack out) {
        return Arrays.stream(items).map(item -> new Pack.Slot(
                ingredient(item), item == null ? 0 : item.getAmount(), out.isSimilar(item))).toList();
    }

    private boolean fits(ItemStack[] items, Formula f) {
        ItemStack out = results.get(f);
        return out != null && Pack.plan(slots(items, out), f, out.getMaxStackSize()) != null;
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
        private int page;
        private String category = "";
        private boolean readyOnly;
        private boolean abilityOnly;
        private Formula detail;

        Guide(Player p, int page) {
            super(Crafting.this.menus, p);
            this.page = page;
        }

        protected int rows() { return 5; }
        protected String title() { return "<gold>조합법 도감"; }
        public boolean liveRefresh() { return true; }

        private void button(int slot, Material type, String label, Runnable action) {
            ItemStack icon = ItemStack.of(type);
            icon.editMeta(meta -> meta.displayName(text(label, YELLOW)));
            set(slot, icon, click -> {
                if (click == ClickType.LEFT) {
                    action.run();
                    refreshSoon();
                }
            });
        }

        private String status(Formula f, Map<String, Integer> stock, ItemStack[] items) {
            if (!active(viewer)) return "경기 중 생존자만 제작 가능";
            if (!f.available(game.state().name())) return RecipeMenu.phaseName(f.phase()) + " 전용";
            if (ledger.left(viewer.getUniqueId(), f) <= 0) return "제작 한도 소진";
            if (f.missing(stock) > 0) return "재료 " + f.missing(stock) + "개 부족";
            return fits(items, f) ? "" : "가방 공간 부족";
        }

        private ItemStack info(Formula f, Map<String, Integer> stock, String reason) {
            ItemStack icon = results.get(f).clone();
            icon.editMeta(meta -> {
                meta.displayName(text(f.name(), GOLD));
                List<Component> lore = new ArrayList<>();
                lore.add(Component.translatable(icon.getType().translationKey()).append(text(" × " + f.amount())));
                lore.add(text(f.category() + " • " + RecipeMenu.phaseName(f.phase()), AQUA));
                if (!f.description().isBlank()) lore.add(text(f.description(), WHITE));
                for (Ability a : f.abilities()) lore.add(text(a.summary(), AQUA));
                lore.addAll(details(f, stock));
                if(!mixes.containsKey(f)) lore.add(text("남은 횟수 " + ledger.left(viewer.getUniqueId(), f) + "/" + f.limit(), YELLOW));
                lore.add(text(reason.isEmpty() ? "좌클릭 • 바로 제작" : reason, reason.isEmpty() ? GREEN : RED));
                if (detail == null) lore.add(text("우클릭 • 상세 보기", GRAY));
                meta.lore(lore);
            });
            return icon;
        }

        private void show(int slot, Formula f, Map<String, Integer> stock, String reason) {
            set(slot, info(f, stock, reason), click -> {
                if (click == ClickType.RIGHT) detail = f;
                if (click == ClickType.LEFT) make(viewer, f);
                refreshSoon();
            });
        }

        protected void draw() {
            closeButton(44);
            Map<String, Integer> stock = stock(viewer);
            ItemStack[] items = viewer.getInventory().getStorageContents();
            if (detail != null && (!results.containsKey(detail) || !allowed(detail))) detail = null;
            if (detail != null) {
                Formula f = detail;
                List<String> cells = GuideIndex.layout(f);
                for (int i = 0; i < 9; i++) {
                    String type = cells.get(i);
                    int index = 10 + 9 * (i / 3) + i % 3;
                    if (type.isEmpty()) {
                        set(index, ItemStack.of(Material.WHITE_STAINED_GLASS_PANE));
                    } else {
                        ItemStack material = ItemStack.of(Material.valueOf(type));
                        int count = stock.getOrDefault(type, 0);
                        int need = f.needs().get(type);
                        material.lore(List.of(text("보유 " + count + " / 필요 " + need, count >= need ? GREEN : RED)));
                        set(index, material);
                    }
                }
                button(22, Material.CRAFTING_TABLE, f.grid().isEmpty() ? "순서 자유" : "작업대 모양 고정", () -> {});
                show(24, f, stock, status(f, stock, items));
                button(36, Material.ARROW, "목록으로", () -> detail = null);
                return;
            }

            List<String> categories = new ArrayList<>();
            categories.add("");
            List<Formula> recipes = visible();
            recipes.stream().map(Formula::category).distinct().filter(s -> !s.isBlank()).forEach(categories::add);
            if (!categories.contains(category)) category = "";
            Map<Formula, String> reasons = new HashMap<>();
            List<Formula> list = GuideIndex.filter(recipes, category, readyOnly, abilityOnly,
                    f -> reasons.computeIfAbsent(f, key -> status(key, stock, items)).isEmpty());
            int last = GuideIndex.lastPage(list.size());
            page = Math.min(page, last);
            int start = page * GuideIndex.PAGE;
            for (int i = start; i < Math.min(start + GuideIndex.PAGE, list.size()); i++) {
                Formula f = list.get(i);
                show(i - start, f, stock, reasons.computeIfAbsent(f, key -> status(key, stock, items)));
            }
            if (list.isEmpty()) button(13, Material.BARRIER, "조건에 맞는 조합법 없음 • 필터 초기화", () -> {
                category = "";
                readyOnly = false;
                abilityOnly = false;
            });
            ItemStack selector = ItemStack.of(Material.BOOKSHELF);
            selector.editMeta(meta -> {
                meta.displayName(text("분류 • " + (category.isEmpty() ? "전체" : category), GOLD));
                meta.lore(List.of(text("좌클릭 다음 • 우클릭 이전 • Shift 전체", GRAY)));
            });
            set(38, selector, click -> {
                int next = categories.indexOf(category) + (click == ClickType.RIGHT ? -1 : 1);
                category = click.isShiftClick() ? "" : categories.get(Math.floorMod(next, categories.size()));
                page = 0;
                refreshSoon();
            });
            button(39, abilityOnly ? Material.ENCHANTED_BOOK : Material.WRITABLE_BOOK,
                    abilityOnly ? "능력 아이템만 표시 중 • 해제" : "능력 아이템만 보기", () -> {
                abilityOnly = !abilityOnly;
                page = 0;
            });
            button(42, readyOnly ? Material.LIME_DYE : Material.GRAY_DYE,
                    readyOnly ? "제작 가능만 표시 중 • 전체 보기" : "전체 표시 중 • 제작 가능만 보기", () -> {
                readyOnly = !readyOnly;
                page = 0;
            });
            button(40, Material.BOOK, list.size() + "개 • " + (page + 1) + "/" + (last + 1) + "쪽", () -> page = 0);
            if (page > 0) button(36, Material.ARROW, "이전 쪽", () -> page--);
            if (page < last) button(43, Material.ARROW, "다음 쪽", () -> page++);
        }
    }
}
