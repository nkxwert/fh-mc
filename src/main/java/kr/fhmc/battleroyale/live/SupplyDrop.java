package kr.fhmc.battleroyale.live;

import kr.fhmc.battleroyale.config.SupplySettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 보급 상자 투하. 좌표를 공지하고 10초 동안 빛기둥을 보여준 뒤 상자를 놓습니다.
 * (낙하 엔티티는 근처에 플레이어가 없으면 움직이지 않으므로, 연출과 설치를 분리했습니다)
 */
public final class SupplyDrop {

    private static final int DELAY_SECONDS = 10;

    private final Plugin plugin;
    private final GameManager game;
    private final Random random = new Random();

    public SupplyDrop(Plugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    /** 현재 자기장 안 무작위 위치에 투하합니다. 게임 월드가 없으면 false */
    public boolean dropRandom() {
        World world = game.worlds().current();
        if (world == null) {
            return false;
        }
        WorldBorder border = world.getWorldBorder();
        double half = Math.max(1, border.getSize() / 2 - 8);
        int x = (int) Math.floor(border.getCenter().getX() + (random.nextDouble() * 2 - 1) * half);
        int z = (int) Math.floor(border.getCenter().getZ() + (random.nextDouble() * 2 - 1) * half);
        world.getChunkAtAsync(x >> 4, z >> 4, true).thenAccept(chunk -> dropAt(world, x, z));
        return true;
    }

    /** 지정한 x, z 지표면에 투하합니다. */
    public void dropAt(World world, int x, int z) {
        Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Location target = ground.getLocation().add(0, 1, 0);
        Messages.broadcast("<gold><bold>📦 보급 상자</bold></gold>가 <white><x>, <z></white> 지점에 <white><sec>초</white> 후 떨어집니다!",
                ph("x", x), ph("z", z), ph("sec", DELAY_SECONDS));
        new BukkitRunnable() {
            int left = DELAY_SECONDS;

            @Override
            public void run() {
                if (!game.worlds().isGameWorld(world)) {
                    cancel(); // 그 사이 게임이 끝남
                    return;
                }
                if (left-- > 0) {
                    Location center = target.clone().add(0.5, 0, 0.5);
                    for (int y = 0; y < 40; y += 2) {
                        world.spawnParticle(Particle.END_ROD, center.clone().add(0, y, 0), 2, 0.1, 0.5, 0.1, 0.0);
                    }
                    return;
                }
                cancel();
                place(world, target);
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void place(World world, Location target) {
        Block block = target.getBlock();
        block.setType(Material.CHEST);
        if (block.getState(false) instanceof Chest chest) {
            fill(chest.getBlockInventory());
        }
        world.strikeLightningEffect(target);
        for (var player : world.getPlayers()) {
            player.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);
        }
        Messages.broadcast("<gold>📦 보급 상자가 <white><x>, <y>, <z></white>에 도착했습니다!",
                ph("x", target.getBlockX()), ph("y", target.getBlockY()), ph("z", target.getBlockZ()));
    }

    /** 후보 중 무작위로 골라 무작위 칸에 넣습니다. */
    void fill(Inventory inventory) {
        SupplySettings supply = game.settings().supply(game.round().mode().soup());
        List<ItemStack> pool = new ArrayList<>(supply.pool());
        Collections.shuffle(pool, random);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) {
            slots.add(i);
        }
        Collections.shuffle(slots, random);
        int count = Math.min(Math.min(supply.picks(), pool.size()), slots.size());
        for (int i = 0; i < count; i++) {
            inventory.setItem(slots.get(i), pool.get(i));
        }
    }
}
