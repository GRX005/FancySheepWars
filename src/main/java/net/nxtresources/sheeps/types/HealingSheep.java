package net.nxtresources.sheeps.types;

import net.nxtresources.enums.SheepType;
import net.nxtresources.sheeps.FancySheep;
import net.nxtresources.sheeps.IStationarySheep;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Objects;

import static net.nxtresources.managers.ItemMgr.healingSheep;

public class HealingSheep extends FancySheep implements IStationarySheep {

    public HealingSheep(Player owner) {
        super(SheepType.HEALING, owner);
    }

    @Override
    public int maxTicks() {
        return 400;
    }

    @Override
    public double radius() {
        return 4.0;
    }

    @Override
    public void give() {
        owner.getInventory().addItem(healingSheep);
    }

    @Override
    public void trail(Location shLoc, World shWrld, Vector shVel) {
        Vector dir = shVel.clone().normalize();
        Vector back = dir.clone().multiply(-1.0).subtract(shVel);
        Location tail = shLoc.clone().add(back.getX(), 0.3 + back.getY(), back.getZ());

        Particle.HAPPY_VILLAGER.builder()
                .location(tail)
                .count(4)
                .offset(0.15, 0.15, 0.15).speed(0.02)
                .spawn();

        Particle.HEART.builder()
                .location(tail.clone().add(dir.clone().multiply(-0.4)))
                .offset(0.2, 0.2, 0.2).speed(0)
                .spawn();

        if (sheep.getTicksLived() % 4 == 0)
            Particle.END_ROD.builder()
                    .location(tail)
                    .offset(0.1, 0.1, 0.1).speed(0.01)
                    .spawn();
    }
//TODO Effect Lesz
    @Override
    public void removeSh(Location loc) {
        sheep.remove();
    }

    @Override
    public void flightTick(int tick, Location location) {
        final DyeColor dc = sheep.getColor();
        if (tick >= 30 && tick < 50) {
            if (tick % 10 == 0) sheep.setColor(dc == DyeColor.PINK ? DyeColor.WHITE : DyeColor.PINK);
        }
        else if (tick >= 50 && tick < 70) {
            if (tick % 5 == 0) sheep.setColor(dc == DyeColor.PINK ? DyeColor.WHITE : DyeColor.PINK);
        }
        else if (tick >= 70) {
            if (tick % 2 == 0) sheep.setColor(dc == DyeColor.PINK ? DyeColor.WHITE : DyeColor.PINK);
        }
    }

    @Override
    public void stationaryTick(Location loc) {
        double radius = radius();
        int tick = sheep.getTicksLived();
//TODO Implement blinking before disappear
        // Rotating ring of green sparkles at ground level
        double angle1 = (tick % 40) / 40.0 * 2 * Math.PI;
        double angle2 = angle1 + Math.PI; // opposite side for symmetry
        for (double a : new double[]{angle1, angle2}) {
            Particle.HAPPY_VILLAGER.builder()
                    .location(loc.clone().add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius))
                    .offset(0.1, 0.05, 0.1).speed(0)
                    .spawn();
        }

        // Gentle upward particles scattered inside the ring
        if (tick % 3 == 0) {
            double r = Math.random() * radius;
            double a = Math.random() * 2 * Math.PI;
            Particle.COMPOSTER.builder()
                    .location(loc.clone().add(Math.cos(a) * r, 0.1, Math.sin(a) * r)).speed(0.04)
                    .spawn();
        }

        // Rising hearts inside the aura
        if (tick % 10 == 0) {
            double r = Math.random() * (radius * 0.6);
            double a = Math.random() * 2 * Math.PI;
            Particle.HEART.builder()
                    .location(loc.clone().add(Math.cos(a) * r, 0.5, Math.sin(a) * r)).speed(0)
                    .spawn();
        }

        // Soft glow at the sheep (center beacon)
        Particle.END_ROD.builder()
                .location(loc.clone().add(0, 0.8, 0))
                .offset(0.15, 0.3, 0.15).speed(0.005)
                .spawn();

        final World world = loc.getWorld();
        for (Player player : world.getNearbyPlayers(loc, radius, radius, radius)) {
            var maxHp = Objects.requireNonNull(player.getAttribute(Attribute.MAX_HEALTH)).getValue();
            var newHp = Math.min(player.getHealth() + 0.1, maxHp);
            player.setHealth(newHp);
            Particle.HEART.builder()
                    .location(loc)
                    .count(3)
                    .offset(2, 2, 2).speed(1)
                    .receivers(player)
                    .spawn();
        }
    }


}
