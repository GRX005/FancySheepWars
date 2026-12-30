package net.nxtresources.sheeps;

import net.nxtresources.Main;
import net.nxtresources.enums.SheepType;
import net.nxtresources.sheeps.types.ExplSheep;
import net.nxtresources.sheeps.types.HealingSheep;
import org.bukkit.*;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.function.Predicate;

public abstract class FancySheep implements IActionSheep {


    /*
    * Harom allapota van a baranyoknak
    *
    * 1. Item (jatekos invjebe) -> ItemMgr.java
    * 2. Kilott barany -> 'sheeps' package
    * 3. forgo barany modell (amit felvesz a jatekos) -> SheepMgr.java
    *
    * */

    public SheepType type;
    public double speed = 1.0;
    public Player owner;
    public Sheep sheep;

    public FancySheep(SheepType type, Player owner) {
        this.type = type;
        this.owner=owner;
    }
    @Override
    public FancySheep getSheep() {
        return this;
    }

    public static FancySheep create(SheepType type, Player owner) {
        return switch (type) {
            case HEALING -> new HealingSheep(owner);
            case EXPLOSIVE -> new ExplSheep(owner);
        };
    }

    private static final double GRAVITY_POWER = 3.0;
    private static final double GRAVITY_LIFT = 0.5;
    private static final int GRAVITY_TRAIL_TICKS = 20;

    protected boolean isGravity;

    public void shoot(boolean gravity) {
        isGravity = gravity;
        var sheepSpawnLoc = owner.getLocation().add(0, 1.8, 0);

        double initialSpeed = gravity ? speed * 3.0 : speed;
        var sheepVel = sheepSpawnLoc.getDirection().multiply(initialSpeed);

        sheepSpawnLoc.add(sheepSpawnLoc.getDirection().multiply(1.5));
        var wrld = sheepSpawnLoc.getWorld();

        Particle.SMOKE.builder()
                .location(sheepSpawnLoc)
                .count(3)
                .offset(0.02, 0.02, 0.02).speed(0.005)
                .spawn();

        sheepSpawnLoc.setPitch(0);
        wrld.spawn(sheepSpawnLoc, Sheep.class, sh -> {
            sheep = sh;
            customize();
            sh.getPersistentDataContainer().set(Main.shKey, PersistentDataType.STRING, type.name());

            final var nmsSh = ((CraftEntity) sh).getHandle();

            // Gravity shot: ONE impulse, never touched again
            if (gravity) {
                sh.setVelocity(owner.getEyeLocation().getDirection()
                        .multiply(GRAVITY_POWER)
                        .add(new Vector(0, GRAVITY_LIFT, 0)));
            }

            final double half = sh.getHeight() / 2;
            final int maxTicks =  80;
            final int[] t = {0};
            final Location[] prev = {sheepSpawnLoc.clone().add(0, half, 0)};
            final Predicate<Entity> target = e -> e instanceof Player p
                    && !p.equals(owner) && p.getGameMode() != GameMode.SPECTATOR;

            Bukkit.getScheduler().runTaskTimer(Main.getInstance(), task -> {
                if (!sh.isValid()) {
                    task.cancel();
                    return;
                }

                if (++t[0] > maxTicks) {
                    task.cancel();
                    removeSh(sh.getLocation());
                    return;
                }

                if (!gravity) sh.setVelocity(sheepVel);
                sh.setFallDistance(0);

                final var shLoc = sh.getLocation();
                if (!gravity || t[0] <= GRAVITY_TRAIL_TICKS) {
                    trail(shLoc, shLoc.getWorld(), sh.getVelocity());
                }
                flightTick(t[0]);

                // Players: sweep the whole path since last tick
                final Location from = prev[0];
                final Location now = shLoc.clone().add(0, half, 0);
                prev[0] = now;

                final Vector step = now.toVector().subtract(from.toVector());
                final double dist = step.length();
                if (dist == 0) step.setY(-1); // a zero direction would throw

                final RayTraceResult hit = wrld.rayTraceEntities(from, step, dist, half, target);

                // Blocks: already computed by vanilla movement
                if (hit != null || nmsSh.horizontalCollision || nmsSh.verticalCollision) {
                    task.cancel();
                    // Put the sheep where it touched the player, not up to 3 blocks past
                    if (hit != null && hit.getHitPosition().distance(from.toVector()) < dist) {
                        sh.teleport(hit.getHitPosition()
                                .toLocation(wrld, shLoc.getYaw(), shLoc.getPitch())
                                .subtract(0, half, 0));
                    }
                    sh.setVelocity(new Vector());
                    //sh.setCollidable(wasCollidable);
                    onAction(sh.getLocation());
                }
            }, 0L, 1L);
        });
    }

    public abstract void give();
    public abstract void trail(Location shLoc, World shWrld, Vector shVel);
    public void customize() {
        sheep.setAware(false); //Instead of setAI false, so it can still move but it won't
        sheep.setCustomNameVisible(true); //Name visible all the time, not just when entity in aim
        sheep.setColor(type.dyeColor());
        sheep.customName(type.displayName());
        //sheep.setCollidable(false);
    }
//Like a TNT, ticking before exploding.
    public void flightTick(int tick) {}

    protected void blink(int tick,DyeColor blinkColor) {
        final DyeColor dc = sheep.getColor();
        if (tick >= 30 && tick < 50) {
            if (tick % 10 == 0) sheep.setColor(dc == this.type.dyeColor() ? blinkColor : this.type.dyeColor());
        }
        else if (tick >= 50 && tick < 70) {
            if (tick % 5 == 0) sheep.setColor(dc == this.type.dyeColor() ? blinkColor : this.type.dyeColor());
        }
        else if (tick >= 70) {
            if (tick % 2 == 0) sheep.setColor(dc == this.type.dyeColor() ? blinkColor : this.type.dyeColor());
        }
    }

    public abstract void removeSh(Location loc);
}
