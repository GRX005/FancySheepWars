package net.nxtresources.listeners;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;

public final class SheepDmg implements Listener {

    // Damage in half-hearts: full up to ~1.2 blocks away, then -1 per block
    private static final double MIN_DAMAGE = 1.0;
    private static final double MAX_DAMAGE = 5.0;
    private static final double DAMAGE_REACH = 6.2;

    // Launch speed in blocks/tick
    private static final double MAX_PUSH = 3.5;
    private static final double MIN_PUSH = 1.0;
    private static final double PUSH_FALLOFF = 0.5; // lost per block of distance
    private static final double UPWARD = 0.7;

    @EventHandler(ignoreCancelled = true)
    public void onSheepDamage(EntityDamageByEntityEvent e) {
        if (e.getCause() != DamageCause.ENTITY_EXPLOSION
                || !(e.getEntity() instanceof Player p)
                || !(e.getDamager() instanceof Sheep s)) return;

        double dist = offset(s, p).length();
        e.setDamage(Math.clamp(DAMAGE_REACH - dist, MIN_DAMAGE, MAX_DAMAGE));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSheepKnockback(EntityPushedByEntityAttackEvent e) {
        if (e.getCause() != EntityKnockbackEvent.Cause.EXPLOSION
                || !(e.getEntity() instanceof Player p)
                || !(e.getPushedBy() instanceof Sheep s)) return;

        e.setCancelled(true); // drop the vanilla push, use ours instead

        Vector push = offset(s, p);
        double dist = push.length();
        if (dist > 0.01) {
            push.multiply(Math.max(MIN_PUSH, MAX_PUSH - dist * PUSH_FALLOFF) / dist);
        }
        p.setVelocity(push.setY(UPWARD));
    }

    private static Vector offset(Entity from, Entity to) {
        return to.getLocation().subtract(from.getLocation()).toVector();
    }
}
