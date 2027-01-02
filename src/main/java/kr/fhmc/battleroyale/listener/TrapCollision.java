package kr.fhmc.battleroyale.listener;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

/** 서 있는 플레이어의 발 좌표를 확장된 충돌 상자에 대고 검사한다. */
final class TrapCollision {
    static boolean blocked(Location from, Location to, Block trap) {
        var world = from.getWorld();
        if (world != to.getWorld()) return false;
        var origin = from.toVector();
        var delta = to.toVector().subtract(origin);
        double length = delta.length();
        if (length < 1e-7) return false;
        if (length > 8) return true;
        double radius = .299999;
        var bounds = BoundingBox.of(origin, to.toVector()).expand(radius,1,radius,radius,1.8,radius);
        for (int x = bounds.getMin().getBlockX(); x <= bounds.getMax().getBlockX(); x++)
            for (int z = bounds.getMin().getBlockZ(); z <= bounds.getMax().getBlockZ(); z++) {
                if (!world.isChunkLoaded(x >> 4,z >> 4)) return true;
                for (int y = Math.max(world.getMinHeight(),bounds.getMin().getBlockY());
                     y <= Math.min(world.getMaxHeight()-1,bounds.getMax().getBlockY()); y++) {
                    if (x == trap.getX() && y == trap.getY() && z == trap.getZ()) continue;
                    Block block = world.getBlockAt(x,y,z);
                    if (block.isPassable()) continue;
                    for (var shape : block.getCollisionShape().getBoundingBoxes()) {
                        var box = shape.clone().shift(x,y,z).expand(radius,1.799999,radius,radius,-.000001,radius);
                        if (!box.contains(origin) && box.rayTrace(origin,delta,length) != null) return true;
                    }
                }
            }
        return false;
    }
}
