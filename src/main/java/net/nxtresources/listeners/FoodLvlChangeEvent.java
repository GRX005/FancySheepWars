package net.nxtresources.listeners;

import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;

public class FoodLvlChangeEvent implements Listener {

    public void onFoodLevel(FoodLevelChangeEvent event) {
        event.setCancelled(true);
    }
}
