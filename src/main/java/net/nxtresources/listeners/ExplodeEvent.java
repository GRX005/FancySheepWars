package net.nxtresources.listeners;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.util.Vector;

public class ExplodeEvent implements Listener {


    @EventHandler
    public void HandleFallingBlocks(EntityExplodeEvent e) {
        if(e.getEntityType()!= EntityType.SHEEP)
            return;
        Vector explCenter = e.getLocation().toVector();
        for (Block block : e.blockList()) {
            // 1. Spawn the FallingBlock entity at the block's center
            FallingBlock fallingBlock = block.getWorld().spawn(
                    block.getLocation().add(0.5, 0, 0.5), // Location
                    FallingBlock.class,                   // Entity Class
                    fb -> fb.setBlockData(block.getBlockData()) // Consumer to configure the entity
            );

            // 2. Calculate velocity based on distance from explosion center
            Vector blockCenter = block.getLocation().toVector().add(new Vector(0.5, 0.7, 0.5));

            // Direction from explosion to block
            Vector velocity = blockCenter.subtract(explCenter);

            // Normalize and scale the velocity (adjust 0.5 or 1.2 to change "blast force")
            // You might want to clamp the Y value so they go up slightly
            velocity.normalize().multiply(0.8).setY(0.7);

            fallingBlock.setVelocity(velocity);

            // 3. Set the original block to AIR immediately so it looks like it "detached", physics is disabled, issues with wata and double chests
            block.setType(Material.AIR, false);

            //Prevent the block from dropping an item when it breaks
            fallingBlock.setDropItem(false);
            fallingBlock.setCancelDrop(true);
        }
        // Clear the block list so the server doesn't try to break them (since we just did)
        e.blockList().clear();
        e.setCancelled(true);
    }

}
