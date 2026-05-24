package net.nxtresources.listeners;

import net.nxtresources.Main;
import net.nxtresources.enums.SetupStep;
import net.nxtresources.enums.SheepType;
import net.nxtresources.managers.Arena;
import net.nxtresources.managers.ArenaMgr;
import net.nxtresources.managers.ItemMgr;
import net.nxtresources.managers.SetupMgr;
import net.nxtresources.menus.ArenaSelectorGui;
import net.nxtresources.sheeps.FancySheep;
import net.nxtresources.utils.MsgCache;
import net.nxtresources.utils.Utils;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;

import static net.nxtresources.managers.ItemMgr.back;
import static net.nxtresources.managers.ItemMgr.saveAndExit;
import static net.nxtresources.managers.SheepMgr.aliveSheeps;
import static org.bukkit.Material.PLAYER_HEAD;

public class InteractEvent implements Listener {

    Map<String, String> formattedList = Map.of(
            "RED", "Red",
            "BLUE", "Blue"
    );

    @EventHandler
    public void openStatusMenu(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Action action = event.getAction();
        ItemStack item = player.getInventory().getItemInMainHand();
        ItemMeta meta = item.getItemMeta();

        if (item.getType() == Material.AIR) return;
        if(meta == null || !meta.hasDisplayName()) return;

        if (item.getType() == PLAYER_HEAD) { //Handle sheep here
            var key = item.getItemMeta().getPersistentDataContainer().get(Main.shKey, PersistentDataType.STRING);
            SheepType type = SheepType.valueOf(key);
            FancySheep sheep = FancySheep.create(type, player);
            sheep.shoot(action.isRightClick());
            aliveSheeps.put(Arena.getTeam(player), sheep.sheep.getUniqueId());
            player.playSound(
                    player.getLocation(),
                    Sound.ENTITY_SHEEP_AMBIENT, // or another sheep-related sound
                    1.0f,                       // volume
                    1.0f                        // pitch
            );
            event.setCancelled(true);
            return;
        }

        if (action == Action.LEFT_CLICK_AIR) return;

        var pdc = meta.getPersistentDataContainer().get(Main.itemData, PersistentDataType.STRING);
        Location setLocation;
        if (event.getClickedBlock() != null) setLocation = event.getClickedBlock().getLocation();
        else setLocation = player.getLocation();
        switch (item.getType()) {
            case BOOK -> {
                if ("ArenaSelector".equals(pdc)) ArenaSelectorGui.open(player);
            }
            case DARK_OAK_DOOR -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if ("SetWaitingLobby".equals(pdc)) {
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    if(session.step != SetupStep.MAP_REGION){
                        if (Utils.isOutsideRegion(setLocation, session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                        if (Utils.isOutsideRegion(setLocation, session.temp.waitingPos1, session.temp.waitingPos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "WAITING_LOBBY_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                    }
                    Utils.drawPoint(setLocation, Color.ORANGE, Color.YELLOW, player.getUniqueId());
                    session.temp.waitingLobby = player.getLocation();
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.setWaitingLobby").replace("%arena_name%", session.arenaName)));
                    Main.getSetupMgr().checkStep(player);
                    event.setCancelled(true);
                }
            }
            case BARRIER -> {
                if("LeaveArena".equals(pdc)) {
                    if (!ArenaMgr.isInArena(player)) {
                        player.sendMessage(Main.color(MsgCache.get("Arena.NotInAnArena")));
                        return;
                    }
                    player.sendMessage(Main.color(MsgCache.get("Arena.Leave")));
                    player.getInventory().clear();
                    ItemMgr.lobbyItems(player);
                    ArenaMgr.leave(player);
                    return;
                }
                if("LeaveSetup".equals(pdc)) {
                    SetupMgr.finish(player, false);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.LeaveSetup")));
                }
            }
            case EMERALD_BLOCK -> {
                var session = SetupMgr.sessions.get(player.getUniqueId());
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if(!SetupMgr.isSetupComplete(session.temp)) {
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.StepsNotComplete")));
                    return;
                }
                if ("SaveAndExit".equals(pdc)) {
                    SetupMgr.finish(player, true);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.ArenaCreated").replace("%arena_name%", session.arenaName)));
                    event.setCancelled(true);
                }
            }
            case BLUE_WOOL -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if ("TeamSelector_Blue".equals(pdc)) {
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    Location playerLoc = player.getLocation().add(0.5, 0, 0.5);
                    if(session.step != SetupStep.MAP_REGION){
                        if(Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                        if(!Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.waitingPos1, session.temp.waitingPos2)) {
                            player.sendMessage(Main.color(MsgCache.get("NotAvailableInWaitingLobby")));
                            event.setCancelled(true);
                            return;
                        }
                    }
                    Utils.drawPoint(setLocation.add(0, 0.5, 0), Color.fromRGB(120, 255, 120), Color.fromRGB(0, 140, 0), player.getUniqueId());
                    session.temp.blueTeamSpawns.add(playerLoc);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.setTeamSpawn").replace("%team%", formattedList.get("BLUE"))));
                    Main.getSetupMgr().checkStep(player);
                    event.setCancelled(true);
                }
            }
            case RED_WOOL -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if ("TeamSelector_Red".equals(pdc)) {
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    Location playerLoc = player.getLocation().add(0.5, 0, 0.5);
                    if(session.step != SetupStep.MAP_REGION){
                        if(Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                        if(!Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.waitingPos1, session.temp.waitingPos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.NotAvailableInWaitingLobby")));
                            event.setCancelled(true);
                            return;
                        }
                    }
                    Utils.drawPoint(setLocation.add(0, 0.5, 0), Color.fromRGB(120, 255, 120), Color.fromRGB(0, 140, 0), player.getUniqueId());
                    session.temp.redTeamSpawns.add(playerLoc);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.setTeamSpawn").replace("%team%", formattedList.get("RED"))));
                    Main.getSetupMgr().checkStep(player);
                    event.setCancelled(true);
                }
            }
            case STONE_AXE -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                var session = SetupMgr.sessions.get(player.getUniqueId());
                if ("MapSelector".equals(pdc)) {
                    if (event.getHand() != EquipmentSlot.HAND) return;
                    var temp = session.temp;

                    if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
                        temp.pos1 = setLocation;
                        Utils.cancelPointTask(player.getUniqueId(), temp.mapPointTask);
                        temp.mapPointTask = null;
                        player.sendMessage(Main.color(MsgCache.get("Arena.Setup.MapRegionSelectorPOS1")
                                .replace("%x%", String.format("%.2f", player.getX()))
                                .replace("%y%", String.format("%.2f", player.getY()))
                                .replace("%z%", String.format("%.2f", player.getZ()))
                        ));
                    } else if (temp.pos1 != null && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                        temp.pos2 = setLocation;
                        if (Utils.isRegionTooSmall(temp.pos1, temp.pos2, 10, 5, 10)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.RegionTooSmall").replace("%min%", "10x5x10")));
                            temp.pos2 = null;
                            event.setCancelled(true);
                            return;
                        }
                        player.sendMessage(Main.color(MsgCache.get("Arena.Setup.MapRegionSelectorPOS2")
                                .replace("%x%", String.format("%.2f", player.getX()))
                                .replace("%y%", String.format("%.2f", player.getY()))
                                .replace("%z%", String.format("%.2f", player.getZ()))
                        ));
                        Utils.cancelPointTask(player.getUniqueId(), temp.mapPointTask);
                        Utils.cancelDustTask(player.getUniqueId(), temp.mapDustTask);
                        temp.mapPointTask = Utils.drawPoint(temp.pos1, Color.RED, Color.PURPLE, player.getUniqueId()); // ← mentés
                        temp.mapDustTask = Utils.drawDust(                                                              // ← mentés
                                temp.pos1, temp.pos2,
                                Color.RED, Color.PURPLE,
                                Math.min(temp.pos1.getY(), temp.pos2.getY()),
                                Math.max(temp.pos1.getY(), temp.pos2.getY()), player.getUniqueId());
                    }
                    Main.getSetupMgr().checkStep(player);
                    event.setCancelled(true);
                }
            }
            case REDSTONE -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if ("Back".equals(pdc)) {
                    if (event.getHand() != EquipmentSlot.HAND) return;
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    Main.getSetupMgr().giveForPrevious(player, session);
                    event.setCancelled(true);
                }
            }
//TODO Make based on team arena : K
            case RED_CONCRETE -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if("SetRedSheep".equals(pdc)) {
                    if (event.getHand() != EquipmentSlot.HAND) return;
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    if(session.step != SetupStep.MAP_REGION){
                        if(Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                        if(!Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.waitingPos1, session.temp.waitingPos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.NotAvailableInWaitingLobby")));
                            event.setCancelled(true);
                            return;
                        }
                    }
                    Utils.drawPoint(setLocation.add(0, 0.5, 0), Color.RED, Color.PURPLE, player.getUniqueId());
                    Location playerLoc = player.getLocation().add(0.5, 1, 0.5);
                    session.temp.redSheepSpawns.add(playerLoc);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.setSheepSpawn").replace("%team%", MsgCache.get("Arena.Teams.Red"))));
                    if (!session.temp.blueSheepSpawns.isEmpty() && !session.temp.redSheepSpawns.isEmpty()) player.getInventory().setItem(6, saveAndExit);
                    event.setCancelled(true);
                }
            }

            case BLUE_CONCRETE -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if("SetBlueSheep".equals(pdc)) {
                    if (event.getHand() != EquipmentSlot.HAND) return;
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    if(session.step != SetupStep.MAP_REGION){
                        if(Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            event.setCancelled(true);
                            return;
                        }
                        if(!Utils.isOutsideRegion(setLocation.add(0, 1, 0), session.temp.waitingPos1, session.temp.waitingPos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.NotAvailableInWaitingLobby")));
                            event.setCancelled(true);
                            return;
                        }
                    }
                    Utils.drawPoint(setLocation.add(0, 0.5, 0), Color.BLUE, Color.AQUA, player.getUniqueId());
                    Location playerLoc = player.getLocation().add(0.5, 1, 0.5);
                    session.temp.blueSheepSpawns.add(playerLoc);
                    player.sendMessage(Main.color(MsgCache.get("Arena.Setup.setSheepSpawn").replace("%team%", MsgCache.get("Arena.Teams.Blue"))));
                    if (!session.temp.blueSheepSpawns.isEmpty() && !session.temp.redSheepSpawns.isEmpty()) player.getInventory().setItem(7, saveAndExit);
                    event.setCancelled(true);
                }
            }

            case GOLDEN_AXE -> {
                if (Utils.clickTick(player)) {
                    event.setCancelled(true);
                    return;
                }
                if ("WaitingLobbySelector".equals(pdc)) {
                    if (event.getHand() != EquipmentSlot.HAND) return;
                    var session = SetupMgr.sessions.get(player.getUniqueId());
                    var temp = session.temp;

                    if(session.step != SetupStep.MAP_REGION) {
                        if(Utils.isOutsideRegion(setLocation, session.temp.pos1, session.temp.pos2)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly").replace("%step%", "MAP_REGION")));
                            return;
                        }
                    }

                    if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
                        temp.waitingPos1 = setLocation;
                        Utils.cancelPointTask(player.getUniqueId(), temp.waitingPointTask);
                        temp.waitingPointTask = null;
                        player.sendMessage(Main.color(MsgCache.get("Arena.Setup.WaitingLobbyRegionSelectorPOS1")
                                .replace("%x%", String.format("%.2f", player.getX()))
                                .replace("%y%", String.format("%.2f", player.getY()))
                                .replace("%z%", String.format("%.2f", player.getZ()))
                        ));
                    } else if (temp.waitingPos1 != null && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                        temp.waitingPos2 = setLocation;


                        if(session.step != SetupStep.MAP_REGION) {
                            if(Utils.isOutsideRegion(setLocation, session.temp.pos1, session.temp.pos2)) {
                                player.sendMessage(Main.color(MsgCache.get("Arena.Setup.InsideOnly")));
                                return;
                            }
                        }
                        if (Utils.isRegionTooSmall(temp.waitingPos1, temp.waitingPos2, 5, 3, 5)) {
                            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.RegionTooSmall").replace("%min%", "5x3x5")));
                            temp.waitingPos2 = null;
                            event.setCancelled(true);
                            return;
                        }

                        player.sendMessage(Main.color(MsgCache.get("Arena.Setup.WaitingLobbyRegionSelectorPOS2")
                                .replace("%x%", String.format("%.2f", player.getX()))
                                .replace("%y%", String.format("%.2f", player.getY()))
                                .replace("%z%", String.format("%.2f", player.getZ()))
                        ));
                        Utils.cancelPointTask(player.getUniqueId(), temp.waitingPointTask);
                        Utils.cancelDustTask(player.getUniqueId(), temp.waitingDustTask);
                        temp.waitingPointTask = Utils.drawPoint(temp.waitingPos1, Color.ORANGE, Color.YELLOW, player.getUniqueId()); // ← mentés
                        temp.waitingDustTask = Utils.drawDust(                                                                        // ← mentés
                                temp.waitingPos1, temp.waitingPos2,
                                Color.ORANGE, Color.YELLOW,
                                Math.min(temp.waitingPos1.getY(), temp.waitingPos2.getY()),
                                Math.max(temp.waitingPos1.getY(), temp.waitingPos2.getY()), player.getUniqueId());
                    }
                    Main.getSetupMgr().checkStep(player);
                    event.setCancelled(true);
                }
            }
            default -> {}
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && !player.hasPermission("fancysheepwars.place") && !item.getPersistentDataContainer().has(Main.placeableKey)) event.setCancelled(true);
    }
}