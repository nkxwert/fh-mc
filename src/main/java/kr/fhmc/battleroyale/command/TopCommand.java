package kr.fhmc.battleroyale.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.game.RoundConfig;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Worlds;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** /top (별칭 /위로): 동굴에서 바로 위 지상으로 올라갑니다. 특수 규칙 메뉴의 /top 설정을 따릅니다. */
public final class TopCommand {

    private final BattleRoyalePlugin plugin;
    private final GameManager game;
    /** 판마다 새로 셉니다(시작 시각으로 판 구분) */
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private final Map<UUID, Integer> uses = new HashMap<>();
    private Object roundKey;

    public TopCommand(BattleRoyalePlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build(), "동굴에서 바로 위 지상으로 올라갑니다", List.of("위로")));
    }

    private LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("top")
                .executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player player) {
                        use(player);
                    }
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }

    private void use(Player player) {
        RoundConfig round = game.round();
        Participant part = game.participant(player.getUniqueId());
        if (round == null || !game.state().isRunning() || part == null || !part.alive()
                || !game.worlds().isGameWorld(player.getWorld())) {
            Messages.send(player, "<red>게임 중인 생존자만 쓸 수 있습니다.");
            return;
        }
        if (player.getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER) {
            Messages.send(player, "<red>지옥에서는 /top 을 쓸 수 없습니다.");
            return;
        }
        if (!round.topEnabled()) {
            Messages.send(player, "<red>이번 판에는 /top 을 쓸 수 없습니다.");
            return;
        }
        if (game.state() != GameState.PREP && !(game.state() == GameState.KILL && round.topInKill())) {
            Messages.send(player, "<red>/top 은 " + (round.topInKill() ? "광물 시간과 킬타임에만" : "광물 시간에만") + " 쓸 수 있습니다.");
            return;
        }
        if (roundKey != round) { // 새 판이면 기록 초기화
            roundKey = round;
            lastUse.clear();
            uses.clear();
        }
        UUID id = player.getUniqueId();
        int used = uses.getOrDefault(id, 0);
        if (round.topMaxUses() > 0 && used >= round.topMaxUses()) {
            Messages.send(player, "<red>이번 판의 /top 사용 횟수(<n>회)를 모두 썼습니다.", ph("n", round.topMaxUses()));
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastUse.get(id);
        if (last != null && now - last < round.topCooldown() * 1000L) {
            long left = (round.topCooldown() * 1000L - (now - last) + 999) / 1000;
            Messages.send(player, "<red><sec>초 뒤에 다시 쓸 수 있습니다.", ph("sec", left));
            return;
        }
        Location loc = player.getLocation();
        Block top = player.getWorld().getHighestBlockAt(loc.getBlockX(), loc.getBlockZ(), HeightMap.MOTION_BLOCKING);
        if (top.getY() < loc.getBlockY()) {
            Messages.send(player, "<yellow>이미 지상입니다.");
            return;
        }
        Material type = top.getType();
        if (type == Material.LAVA || type == Material.WATER || type == Material.MAGMA_BLOCK || type == Material.FIRE) {
            Messages.send(player, "<red>위가 " + (type == Material.WATER ? "물" : "용암·불") + "이라 올라갈 수 없습니다.");
            return;
        }
        lastUse.put(id, now);
        uses.put(id, used + 1);
        player.teleport(top.getLocation().add(0.5, 1, 0.5).setDirection(loc.getDirection()));
        player.setFallDistance(0);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.4f);
        String count = round.topMaxUses() > 0 ? " <dark_gray>(" + (used + 1) + "/" + round.topMaxUses() + ")" : "";
        Messages.send(player, "<green>지상으로 올라왔습니다." + count);
    }
}
