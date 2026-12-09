package kr.fhmc.battleroyale.modifier;

import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 처치 시 골든 헤드 드롭: 참가자가 탈락하면 머리가 떨어지고, 우클릭하면 강한 회복 효과를 얻습니다. */
public final class GoldenHeadModifier extends Modifier {

    private NamespacedKey key;

    @Override
    public String id() {
        return "golden_head";
    }

    @Override
    public String displayName() {
        return "골든 헤드";
    }

    @Override
    public Material icon() {
        return Material.PLAYER_HEAD;
    }

    @Override
    public List<String> description() {
        return List.of("참가자가 탈락하면 골든 헤드가 떨어집니다.",
                "우클릭하면 재생 II(8초)와 흡수 I(2분)을 얻습니다.");
    }

    private NamespacedKey key() {
        if (key == null) {
            key = new NamespacedKey(plugin, "golden_head");
        }
        return key;
    }

    ItemStack createHead(Player owner) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(owner);
            meta.displayName(Messages.mm("<!italic><gold><bold>골든 헤드</bold> <gray>(" + owner.getName() + ")"));
            meta.lore(List.of(Messages.mm("<!italic><gray>우클릭: 재생 II 8초 + 흡수 I 2분")));
            meta.getPersistentDataContainer().set(key(), PersistentDataType.BYTE, (byte) 1);
        });
        return head;
    }

    private boolean isHead(ItemStack item) {
        return item != null && item.getType() == Material.PLAYER_HEAD && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key(), PersistentDataType.BYTE);
    }

    /** 탈락 처리(HIGH)보다 먼저 실행되어 아직 생존 상태일 때 머리를 추가합니다. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Participant participant = game.participant(player.getUniqueId());
        if (participant != null && participant.alive() && game.state().isRunning() && isGameWorld(player.getWorld())) {
            event.getDrops().add(createHead(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (!isHead(item)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.hasCooldown(Material.PLAYER_HEAD)) {
            return;
        }
        item.subtract();
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 8 * 20, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 120 * 20, 0));
        player.setCooldown(Material.PLAYER_HEAD, 20);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_BURP, 1f, 1f);
        Messages.send(player, "<gold>골든 헤드</gold>를 먹었습니다!");
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isHead(event.getItemInHand())) {
            event.setCancelled(true);
        }
    }
}
