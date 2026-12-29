package net.nxtresources.sheeps;

import net.nxtresources.Main;
import net.nxtresources.enums.SheepType;
import net.nxtresources.sheeps.types.ExplSheep;
import net.nxtresources.sheeps.types.HealingSheep;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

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

//TODO Read papper particle docs, use ParticleBuilder for explosion and other effects : K

    public void shoot(boolean gravity) {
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
            final int[] t = {0};

            final boolean[] transitioned = {false};

            Bukkit.getScheduler().runTaskTimer(Main.getInstance(), task -> {
                if (!sh.isValid()) {
                    task.cancel();
                    return;
                }

                if (++t[0] > 80) {
                    task.cancel();
                    removeSh(sh.getLocation());
                    return;
                }

                // --- KÉTFAZISÚ GRAVITÁCIÓS FIZIKA ---
                if (gravity) {
                    if (t[0] <= 7) {
                        // 1. FÁZIS (Első 7 tick / ~0.35 mp):
                        // A 'vel' vektor változatlan marad. Teljesen egyenesen repül 3x sebességgel.
                    } else {
                        // 2. FÁZIS (A 7. tick után): Beindul a gravitáció és lelassul normál sebességre
                        if (!transitioned[0]) {
                            //visszaállítjuk a normál 'speed' értékre
                            sheepVel.multiply(0.3);
                            transitioned[0] = true;
                        }

                        sheepVel.setY(sheepVel.getY() - 0.06);
                        sheepVel.setX(sheepVel.getX() * 0.98);
                        sheepVel.setZ(sheepVel.getZ() * 0.98);
                    }
                }
                sh.setVelocity(sheepVel);

                var shLoc = sh.getLocation();
                trail(shLoc, shLoc.getWorld(), sh.getVelocity());
                flightTick(t[0], shLoc);

                if (nmsSh.horizontalCollision || nmsSh.verticalCollision || !wrld.getNearbyEntities(sh.getBoundingBox(), e -> e instanceof Player p && !p.equals(owner)).isEmpty()) {
                    task.cancel();
                    sh.setVelocity(new Vector());
                    onAction(sheepSpawnLoc);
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
        sheep.setCollidable(false);
    }
//Like a TNT, ticking before exploding.
    public void flightTick(int tick, Location loc) {}

    public abstract void removeSh(Location loc);
}
