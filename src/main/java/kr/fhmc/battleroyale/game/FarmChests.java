package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.ModeRules;
import kr.fhmc.battleroyale.config.SupplySettings;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;
import static kr.fhmc.battleroyale.config.ModeRules.Flag.*;

/** Temporary round world only. Never load distant chunks just to refill loot. */
final class FarmChests {
    private final Random random=new Random();
    private static final class Box {
        final Location location;
        int due;
        Box(Location location, int due) { this.location = location; this.due = due; }
    }

    private final List<Box> boxes = new ArrayList<>();
    private final List<Material> choices = new ArrayList<>();
    private static final NamespacedKey MARK=NamespacedKey.fromString("fhbattleroyale:farm");
    private World world;
    private ModeRules mode;
    private List<Location> origins=List.of();
    private List<ItemStack> pool=List.of();
    private int picks, age, attempts, pending, generation, cursor;


    void clear() {
        generation++;
        world=null;
        origins=List.of();
        boxes.clear();
        choices.clear();
        pool=List.of();
        age=attempts=pending=cursor=0;
    }

    void start(World w,ModeRules rules,SupplySettings supply,List<Location> spots) {
        clear();
        if (!rules.on(CHESTS)) return;
        world=w;
        mode=rules;
        origins=List.copyOf(spots);
        if(mode.on(MIX)) {
            if(mode.on(CACTUS)) choices.add(Material.CACTUS);
            if(mode.on(COCOA)) choices.add(Material.COCOA_BEANS);
            if(mode.on(POPPY)) choices.add(Material.POPPY);
            if(mode.on(DANDELION)) choices.add(Material.DANDELION);
        }
        pool=mode.on(POOL) ? supply.pool() : List.of();
        picks=supply.picks();
        tick();
    }

    void tick() {
        if(world==null) return;
        age++;
        int token=generation;
        int range=Math.max(2,(int)world.getWorldBorder().getSize()/2-4);
        for(int n=0;n<6 && pending<6 && boxes.size()+pending<mode.chests() && attempts<mode.chests()*12;n++) {
            int index=attempts++;
            Location origin=origins.get(index%origins.size());
            boolean nearby=index<origins.size()*3;
            int x=nearby?origin.getBlockX()+random.nextInt(-16,17):random.nextInt(-range,range);
            int z=nearby?origin.getBlockZ()+random.nextInt(-16,17):random.nextInt(-range,range);
            if(Math.abs(x)>range || Math.abs(z)>range) continue;
            pending++;
            world.getChunkAtAsync(x>>4,z>>4).whenComplete((chunk,error)->{
                if(generation!=token) return;
                pending--;
                if(error!=null || chunk==null || !chunk.isLoaded()) return;
                place(x,z);
            });
        }
        if(mode.refill()==0 || boxes.isEmpty()) return;
        for(int n=0;n<Math.min(16,boxes.size());n++) {
            Box box = boxes.get(cursor++ % boxes.size());
            Location loc = box.location;
            if (age < box.due || !loc.isChunkLoaded()) continue;
            if(loc.getBlock().getState(false) instanceof Chest chest &&
                    chest.getPersistentDataContainer().has(MARK,PersistentDataType.BYTE) &&
                    chest.getBlockInventory().isEmpty() && chest.getBlockInventory().getViewers().isEmpty()) {
                stock(chest);
                box.due = age + mode.refill();
            }
        }
    }

    private static double distanceSquared(Location loc, int x, int z) {
        double dx = x - loc.getX(), dz = z - loc.getZ();
        return dx * dx + dz * dz;
    }

    private void place(int x,int z) {
        if(!world.getWorldBorder().isInside(new Location(world,x,0,z))) return;
        for (Box box : boxes) if (distanceSquared(box.location, x, z) < 36) return;
        for(Location loc:origins) if(distanceSquared(loc, x, z) < 9) return;
        Block ground=world.getHighestBlockAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if(mode.arena() && ground.getY()!=kr.fhmc.battleroyale.world.MushroomArena.FLOOR) return;
        if(!ground.getType().isSolid() || ground.getY()>=world.getMaxHeight()-2) return;
        Block b=ground.getRelative(0,1,0);
        if(!b.isEmpty() || !b.getRelative(0,1,0).isEmpty()) return;
        b.setType(Material.CHEST,false);
        if(!(b.getState() instanceof Chest chest)) return;
        chest.getPersistentDataContainer().set(MARK,PersistentDataType.BYTE,(byte)1);
        if(!chest.update(false,false)) return;
        stock(chest);
        boxes.add(new Box(b.getLocation(), age + mode.refill()));
    }

    private void stock(Chest chest) {
        var inv=chest.getBlockInventory();
        inv.addItem(ItemStack.of(Material.MUSHROOM_STEW),ItemStack.of(Material.MUSHROOM_STEW));
        if(!choices.isEmpty() || mode.on(VANILLA) || mode.on(MIX) && mode.on(BOTH)) {
            inv.addItem(ItemStack.of(Material.BOWL,4));
            if(mode.on(VANILLA)) inv.addItem(ItemStack.of(Material.RED_MUSHROOM,2),ItemStack.of(Material.BROWN_MUSHROOM,2));
            if(!choices.isEmpty()) inv.addItem(ItemStack.of(choices.get(random.nextInt(choices.size())),4));
            if(mode.on(MIX) && mode.on(BOTH)) inv.addItem(ItemStack.of(Material.POPPY,2),ItemStack.of(Material.DANDELION,2));
        }
        if(mode.on(POOL) && !pool.isEmpty())
            for(int i=0;i<picks && inv.firstEmpty()>=0;i++) inv.addItem(pool.get(random.nextInt(pool.size())).clone());
    }
}
