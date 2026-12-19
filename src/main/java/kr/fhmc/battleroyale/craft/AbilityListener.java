package kr.fhmc.battleroyale.craft;

import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.modifier.AutoSmeltModifier;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static kr.fhmc.battleroyale.craft.Ability.Trigger.*;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** 능력은 게임 월드에서만 동작합니다. 발사체는 명중 시 손에 든 무기 대신 발사 당시 무기를 사용합니다. */
final class AbilityListener implements Listener {
    private final GameManager game;
    private final Crafting crafting;
    private final NamespacedKey key;
    private final Map<String, Formula> recipes = new HashMap<>();
    private final AbilityClock clock = new AbilityClock();
    private boolean reflecting;
    private int elapsed;

    AbilityListener(GameManager game, Crafting crafting) {
        this.game = game;
        this.crafting = crafting;
        key = new NamespacedKey(game.plugin(), "ability_recipe");
    }

    void reset() { clock.reset(); elapsed = 0; }
    void clear() { recipes.clear(); }
    boolean marked(ItemStack item) {
        return item != null && item.getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    void decorate(Formula f, ItemStack item) {
        if (marked(item)) throw new IllegalArgumentException("능력 아이템은 결과물 원본으로 복사할 수 없습니다.");
        if (f.abilities().isEmpty()) return;
        recipes.put(f.id(), f);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, f.id());
            if (!meta.hasDisplayName()) meta.displayName(text(f.name(), AQUA));
            List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            for (Ability a : f.abilities()) lore.add(text(a.summary(), AQUA));
            meta.lore(lore);
        });
    }

    private Formula lookup(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        Formula f = recipes.get(item.getPersistentDataContainer().get(key, PersistentDataType.STRING));
        return f != null && item.getType().name().equals(f.result()) ? f : null;
    }

    void tick() {
        if (recipes.isEmpty() || game.isPaused() || !game.state().isRunning()) return;
        clock.tick();
        if (++elapsed % 20 != 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (crafting.active(p)) for (Formula f : equipped(p, false)) fire(p, f, WEAR, null, null, null);
        }
    }

    private Set<Formula> equipped(Player p, boolean includeHand) {
        Set<Formula> unique = new LinkedHashSet<>();
        if (includeHand) unique.add(lookup(p.getInventory().getItemInMainHand()));
        for (ItemStack item : p.getInventory().getArmorContents()) unique.add(lookup(item));
        unique.remove(null);
        return unique;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick()
                || !crafting.active(e.getPlayer()) || recipes.isEmpty()) return;
        Formula f = lookup(e.getItem());
        if (f == null || f.abilities().stream().noneMatch(a -> a.trigger() == USE)) return;
        if (e.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
                && e.useItemInHand() == Event.Result.DENY) return;
        e.setCancelled(true);
        fire(e.getPlayer(), f, USE, null, null, null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mine(BlockDropItemEvent e) {
        if (recipes.isEmpty() || e.getItems().isEmpty() || !crafting.active(e.getPlayer())) return;
        Material type = e.getBlockState().getType();
        if (!type.name().endsWith("_ORE") && type != Material.ANCIENT_DEBRIS) return;
        Player p = e.getPlayer();
        Formula f = lookup(p.getInventory().getItemInMainHand());
        if (f != null) fire(p, f, MINE, null, null, e);
    }

    private boolean opponent(Player attacker, Player victim) {
        return crafting.active(attacker) && game.isAliveParticipant(victim)
                && game.worlds().isGameWorld(victim.getWorld())
                && Ability.pvpAllowed(game.state() == GameState.KILL, victim.equals(attacker),
                    game.isTeamGame() && game.teams().sameTeam(attacker.getUniqueId(), victim.getUniqueId()),
                    game.round().friendlyFire());
    }

    private Formula weapon(Player attacker, Entity direct) {
        if (direct instanceof Trident trident) return lookup(trident.getItemStack());
        if (direct instanceof AbstractArrow arrow) return lookup(arrow.getWeapon());
        return direct == attacker ? lookup(attacker.getInventory().getItemInMainHand()) : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent e) {
        if (reflecting || recipes.isEmpty() || e.getFinalDamage() <= 0
                || !(e.getEntity() instanceof Player victim) || !crafting.active(victim)) return;
        Entity direct = e.getDamager();
        if (!(direct instanceof Player || direct instanceof AbstractArrow)) return;
        if (!(e.getDamageSource().getCausingEntity() instanceof Player attacker)
                || !opponent(attacker, victim)) return;
        if (direct instanceof Player && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        Formula f = weapon(attacker, direct);
        Ability.Trigger trigger = direct instanceof Player ? ATTACK : SHOT;
        // 먼저 피해량을 확정한 후 흡혈과 반사에 같은 최종 피해를 적용합니다.
        if (f != null) apply(attacker, f, trigger, victim, e, null, true);
        Set<Formula> defense = equipped(victim, true);
        for (Formula armor : defense) apply(victim, armor, HURT, attacker, e, null, true);
        if (e.getFinalDamage() <= 0) return;
        if (f != null) fire(attacker, f, trigger, victim, e, null);
        for (Formula armor : defense) fire(victim, armor, HURT, attacker, e, null);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void kill(PlayerDeathEvent e) {
        if (reflecting || recipes.isEmpty() || !(e.getDamageSource().getCausingEntity() instanceof Player attacker)
                || !opponent(attacker, e.getPlayer())) return;
        Formula f = weapon(attacker, e.getDamageSource().getDirectEntity());
        if (f != null) fire(attacker, f, KILL, null, null, null);
    }

    private void fire(Player p, Formula f, Ability.Trigger trigger, Player enemy,
                      EntityDamageByEntityEvent hit, BlockDropItemEvent drop) {
        apply(p, f, trigger, enemy, hit, drop, false);
    }

    private void apply(Player p, Formula f, Ability.Trigger trigger, Player enemy,
                       EntityDamageByEntityEvent hit, BlockDropItemEvent drop, boolean adjustDamage) {
        for (int i = 0; i < f.abilities().size(); i++) {
            Ability a = f.abilities().get(i);
            if (a.trigger() != trigger) continue;
            if (adjustDamage != (a.effect() == Ability.Effect.DAMAGE || a.effect() == Ability.Effect.REDUCE)) continue;
            var id = new AbilityClock.Key(p.getUniqueId(), f.id(), i);
            if (a.effect() == Ability.Effect.CLEANSE && !p.hasPotionEffect(PotionEffectType.POISON)
                    && !p.hasPotionEffect(PotionEffectType.SLOWNESS) && p.getFireTicks() <= 0) {
                if (trigger == USE) p.sendActionBar(text("해제할 중독, 구속, 화상이 없습니다.", GRAY));
                continue;
            }
            if (!clock.activate(id, a, ThreadLocalRandom.current().nextInt(100))) {
                if (trigger == USE) p.sendActionBar(text(a.effect().label + " • " +
                        (clock.seconds(id) > 0 ? clock.seconds(id) + "초 남음" : "발동 실패"), YELLOW));
                continue;
            }
            int n = a.power();
            switch (a.effect()) {
                case HEAL -> heal(p, n);
                case DRAIN -> heal(p, a.bounded(hit.getFinalDamage(), enemy.getHealth()));
                case DAMAGE -> hit.setDamage(hit.getDamage() + n);
                case REDUCE -> hit.setDamage(Math.max(0, hit.getDamage() - n));
                case FIRE -> enemy.setFireTicks(Math.max(enemy.getFireTicks(), a.duration() * 20));
                case REFLECT -> {
                    double amount = a.bounded(hit.getFinalDamage(), p.getHealth());
                    if (amount > 0) {
                        reflecting = true;
                        try { enemy.damage(amount, p); }
                        finally { reflecting = false; }
                    }
                }
                case DASH -> p.setVelocity(p.getLocation().getDirection().multiply(0.45 * n).setY(0.32));
                case CLEANSE -> {
                    p.removePotionEffect(PotionEffectType.POISON);
                    p.removePotionEffect(PotionEffectType.SLOWNESS);
                    p.setFireTicks(0);
                }
                case SMELT -> AutoSmeltModifier.smelt(drop);
                case EXTRA -> {
                    for (Item entity : drop.getItems()) {
                        ItemStack stack = entity.getItemStack();
                        if (stack.getType() == drop.getBlockState().getType()) continue;
                        entity.setItemStack(stack.asQuantity(Math.min(stack.getMaxStackSize(), stack.getAmount() + n)));
                        break;
                    }
                }
                default -> {
                    Player target = switch (a.effect()) {
                        case POISON, SLOWNESS -> enemy;
                        default -> p;
                    };
                    PotionEffectType type = switch (a.effect()) {
                        case SPEED -> PotionEffectType.SPEED;
                        case RESISTANCE -> PotionEffectType.RESISTANCE;
                        case ABSORPTION -> PotionEffectType.ABSORPTION;
                        case REGENERATION -> PotionEffectType.REGENERATION;
                        case STRENGTH -> PotionEffectType.STRENGTH;
                        case JUMP_BOOST -> PotionEffectType.JUMP_BOOST;
                        case NIGHT_VISION -> PotionEffectType.NIGHT_VISION;
                        case HASTE -> PotionEffectType.HASTE;
                        case POISON -> PotionEffectType.POISON;
                        case SLOWNESS -> PotionEffectType.SLOWNESS;
                        default -> throw new IllegalStateException();
                    };
                    target.addPotionEffect(new PotionEffect(type, a.duration() * 20, n - 1, true, false));
                }
            }
            if (trigger != WEAR && trigger != MINE)
                p.sendActionBar(text(f.name() + " • " + a.effect().label + " 발동", AQUA));
        }
    }

    private static void heal(Player p, double amount) {
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null && amount > 0 && !p.isDead()) p.setHealth(Math.min(max.getValue(), p.getHealth() + amount));
    }
}
