package net.nxtresources.sheeps;

import org.bukkit.Location;

public interface IExplodableSheep extends IActionSheep {
    void onExplode(Location loc);

    @Override
    default void onAction(Location loc) {
        onExplode(loc);
    }
}
