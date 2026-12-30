package net.nxtresources.managers;

import net.nxtresources.Main;
import net.nxtresources.enums.SheepType;
import net.nxtresources.sheeps.FancySheep;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class SheepSpawnMgr {

    private static final double ORBIT_R = 0.02;
    private static final double ROT_SPEED = 5; // degrees per tick
    private static final double BOB_SPEED = 0.1;
    private static final double BOB_AMP = 0.2;

    private static final List<PickableSheep> SpawnedSheep = new ArrayList<>();
    private static BukkitTask ticker;

    public static void spawnSheep(Location loc, SheepType type) {
        if (isOccupied(loc)) return;

        Sheep sheep = loc.getWorld().spawn(loc, Sheep.class, false, s -> {
            s.setAI(false);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setPersistent(false); // don't save it, or it comes back frozen after a chunk unload
            s.setBaby();
            s.setAgeLock(true);
            s.setColor(type.dyeColor());
            s.customName(type.displayName());
            s.setCustomNameVisible(true);
            s.getPersistentDataContainer().set(Main.sheepKickupKey, PersistentDataType.STRING, type.name());
        });
        if (!sheep.isValid()) { // spawn cancelled or chunk not loaded
            sheep.remove();
            return;
        }

        SpawnedSheep.add(new PickableSheep(sheep, type, loc.clone()));
        if (ticker == null) ticker = Bukkit.getScheduler().runTaskTimer(Main.getInstance(), SheepSpawnMgr::tick, 1L, 1L);
    }

    public static void rmSheeps(World w) {
        for (Sheep sheep : w.getEntitiesByClass(Sheep.class)) {
            if (isPickup(sheep)) sheep.remove();
        }
    }

    public static List<Location> getFreeSheepSpawns(Collection<Location> locations) {
        List<Location> free = new ArrayList<>(locations);
        free.removeIf(SheepSpawnMgr::isOccupied);
        return free;
    }

    public static boolean isPickup(Entity e) {
        return e.getPersistentDataContainer().has(Main.sheepKickupKey, PersistentDataType.STRING);
    }

    private static boolean isOccupied(Location loc) {
        for (PickableSheep p : SpawnedSheep) {
            if (p.sheep.isValid() && p.sheep.getWorld().equals(loc.getWorld()) && p.spawnLoc.distanceSquared(loc) < 1) return true;
        }
        return false;
    }

    private static void tick() {
        for (PickableSheep p : List.copyOf(SpawnedSheep)) { // copy, because give() may spawn or remove sheep
            if (!p.sheep.isValid()) {
                SpawnedSheep.remove(p);
                continue;
            }
            p.animate();
            if (p.age % 2 == 0) p.tryCollect();
        }
    }

    private static final class PickableSheep {
        final Sheep sheep;
        final SheepType type;
        final Location spawnLoc;
        final net.minecraft.world.entity.Entity handle;
        int age;

        PickableSheep(Sheep sheep, SheepType type, Location spawnLoc) {
            this.sheep = sheep;
            this.type = type;
            this.spawnLoc = spawnLoc;
            this.handle = ((CraftEntity) sheep).getHandle();
        }

        void animate() {
            double deg = ++age * ROT_SPEED % 360, rad = Math.toRadians(deg);
            // Not teleport(): that fires an event and sends a packet to every viewer on each call
            handle.snapTo(
                    spawnLoc.getX() + ORBIT_R * Math.cos(rad),
                    spawnLoc.getY() + BOB_AMP + BOB_AMP * Math.sin(age * BOB_SPEED),
                    spawnLoc.getZ() + ORBIT_R * Math.sin(rad),
                    (float) (180 - deg), 0F);
        }

        void tryCollect() {
            for (Player player : spawnLoc.getNearbyPlayers(0.5, 1)) {
                SpawnedSheep.remove(this);
                sheep.remove();
                FancySheep.create(type, player).give();
                spawnLoc.getWorld().playSound(spawnLoc, Sound.ENTITY_ITEM_PICKUP, 1F, 1F);
                return;
            }
        }
    }
}