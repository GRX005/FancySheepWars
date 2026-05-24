package net.nxtresources.sheeps;

import net.nxtresources.Main;
import net.nxtresources.enums.SheepType;
import net.nxtresources.sheeps.types.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

public abstract class FancySheep {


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

    public static FancySheep create(SheepType type, Player owner) {
        return switch (type) {
            case HEALING -> new HealingSheep(owner);
            case EXPLOSIVE -> new ExplSheep(owner);
        };
    }

//TODO Read papper particle docs, use ParticleBuilder for explosion and other effects : K

    public void shoot(boolean gravity) {
        var loc = owner.getLocation().add(0, 1.8, 0);
        var vel = loc.getDirection().multiply(speed); // Pre-calculate velocity
        loc.add(vel.clone().multiply(1.5 / speed));
        var wrld = loc.getWorld();

        Particle.SMOKE.builder()
                .location(loc)
                .count(3)
                .offset(0.02, 0.02, 0.02)
                .extra(0.005)
                .spawn();

        wrld.spawn(loc, Sheep.class, sh -> {
            //sh.setVelocity(dir.clone().multiply(speed)); //first kick
            sheep = sh;
            customize();
            sh.setGravity(false);
            sh.getPersistentDataContainer().set(Main.shKey, PersistentDataType.STRING, type.name());
            //Location shLoc = sh.getLocation();
            final var nmsSh = ((CraftEntity) sh).getHandle();
            final int[] t = {0};
            final double[] yVel = {vel.getY()};

            Bukkit.getScheduler().runTaskTimer(Main.getInstance(), task -> {
                //int t = timer.getAndIncrement();
                if (!sh.isValid()) {
                    task.cancel();
                    return;
                }
                if (++t[0] > 80) {
                    task.cancel();
                    removeSh();
                    return;
                }
                if (gravity) {
                    yVel[0] = (yVel[0] - 0.03) * 0.99;
                }
                sh.setVelocity(new Vector(vel.getX(), yVel[0], vel.getZ()));
                var shLoc = sh.getLocation();

                trail(shLoc, shLoc.getWorld(), sheep.getVelocity());
                tick(t[0], shLoc);

                if(nmsSh.horizontalCollision || nmsSh.verticalCollision || !wrld.getNearbyEntities(sh.getBoundingBox(), e -> e instanceof Player p && !p.equals(owner)).isEmpty()) {
                    task.cancel();
                    sh.setVelocity(new Vector());
                    explode();
                }
            }, 0L, 1L);
        });
    }

    public abstract void explode();
    public abstract void give();
    public abstract void trail(Location shLoc, World shWrld, Vector shVel);
    public void customize() {
        sheep.setAware(false); //Instead of setAI false, so it can still move but it won't
        sheep.setCustomNameVisible(true); //Name visible all the time, not just when entity in aim
        sheep.setColor(type.dyeColor());
        sheep.customName(type.displayName());
        sheep.setCollidable(false);
    }
//Like a TNT, ticking before exploding.
    public void tick(int tick, Location loc) {}

    public abstract void removeSh();
}
