package net.nxtresources.sheeps;

import org.bukkit.Location;

public interface IActionSheep {
    void onAction(Location loc);
    FancySheep getSheep();
}
