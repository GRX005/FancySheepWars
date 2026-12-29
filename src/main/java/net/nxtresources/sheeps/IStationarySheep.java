package net.nxtresources.sheeps;

import net.nxtresources.Main;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Sheep;

public interface IStationarySheep extends IActionSheep {
    void stationaryTick(Location loc);

    int maxTicks();
    double radius();

    @Override
    default void onAction(Location loc) {
        final int[] ticksRun = {0};
        Sheep sheepEntity = getSheep().sheep;
        //Set the sheep's color back to its original if it landed in time after it started blinking
        sheepEntity.setColor(getSheep().type.dyeColor());

        Bukkit.getScheduler().runTaskTimer(Main.getInstance(), station -> {
            if(ticksRun[0]>=maxTicks() || sheepEntity.isDead()) {
                if (!sheepEntity.isDead())
                    sheepEntity.remove();
                station.cancel();
                return;
            }
            stationaryTick(sheepEntity.getLocation());
            ticksRun[0]++;


        }, 0L,1L);
    }
}
