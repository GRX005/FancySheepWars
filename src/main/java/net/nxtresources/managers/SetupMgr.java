package net.nxtresources.managers;

import net.nxtresources.Main;
import net.nxtresources.enums.BoardType;
import net.nxtresources.enums.SetupStep;
import net.nxtresources.managers.scoreboard.Board;
import net.nxtresources.managers.scoreboard.BoardMgr;
import net.nxtresources.utils.MsgCache;
import net.nxtresources.utils.Utils;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.nxtresources.managers.ItemMgr.*;

public class SetupMgr {

    public static final Map<UUID, SessionData> sessions = new HashMap<>();

    public static class SessionData {

        public final UUID uuid;
        public final String arenaName;
        public final Arena.Temp temp;
        public SetupStep step;

        public SessionData(Player player, String arenaName, int arenaSize) {
            this.uuid = player.getUniqueId();
            this.arenaName = arenaName;
            this.temp = new Arena.Temp(arenaName, arenaSize);
            this.step = SetupStep.MAP_REGION;
        }

    }

    public int start(Player player, String name, int size, boolean isTemporary) {
        UUID uuid = player.getUniqueId();
        if(sessions.containsKey(uuid)) return 1; //is in setup

        if(isTemporary) {
            BoardMgr.setBoard(player, new Board(BoardType.SETUP));
            SessionData session = new SessionData(player, name, size);
            sessions.put(uuid, session);
            player.getInventory().clear();
            player.getInventory().setItem(0, selectorTool);
            player.getInventory().setItem(8, leaveSetup);
        }
        return 0; //temp arena succ. created
    }

    public static void finish(Player player, boolean success) {
        UUID uuid = player.getUniqueId();
        SessionData session = sessions.remove(uuid);
        Arena.Temp tempData = session.temp;
        Arena arena = new Arena(tempData.name, tempData.size);
        if(success){
            arena.setWaitingLobby(tempData.waitingLobby);
            arena.setPos1(tempData.pos1);
            arena.setPos2(tempData.pos2);
            arena.setWaitingPos1(tempData.waitingPos1);
            arena.setWaitingPos2(tempData.waitingPos2);
            arena.wName =tempData.pos1.getWorld().getName();
            arena.setRedSheepSpawns(tempData.redSheepSpawns);
            arena.setBlueSheepSpawns(tempData.blueSheepSpawns);
            arena.setBlueTeamSpawns(tempData.blueTeamSpawns);
            arena.setRedTeamSpawns(tempData.redTeamSpawns);
            ArenaMgr.arenas.add(arena);
            ArenaMgr.saveArena(arena);
            player.getInventory().clear();
            ItemMgr.lobbyItems(player);
            WorldMgr.getInst().saveAsync(tempData.pos1.getWorld(),arena.name,arena.pos1,arena.pos2);
            //for draw dust removing
        } else {
            player.getInventory().clear();
            ItemMgr.lobbyItems(player);
            //for draw dust removing
        }
        BoardMgr.setBoard(player, new Board(BoardType.LOBBY));
        Utils.endTasks(uuid);
    }

    public void giveForNext(Player player, SetupStep step) {
        player.getInventory().clear();
        switch (step) {
            case MAP_REGION -> player.getInventory().setItem(0, selectorTool);
            case LOBBY_REGION -> player.getInventory().setItem(0, waitingSelectorTool);
            case LOBBY_SPAWN -> player.getInventory().setItem(0, setwaitinglobby);
            case RED_TEAM_SPAWNS -> player.getInventory().setItem(0, red);
            case BLUE_TEAM_SPAWNS -> player.getInventory().setItem(0, blue);
            case SHEEP_SPAWNS -> {
                player.getInventory().setItem(0, setRedSheep);
                player.getInventory().setItem(1, setBlueSheep);
            }
        }
        player.getInventory().setItem(7, back);
        player.getInventory().setItem(8, leaveSetup);
    }
    public void giveForPrevious(Player player, SessionData session) {
        player.getInventory().clear();
        SetupStep step = session.step;
        switch (step) {
            case LOBBY_REGION -> player.getInventory().setItem(0, selectorTool);
            case LOBBY_SPAWN -> player.getInventory().setItem(0, waitingSelectorTool);
            case RED_TEAM_SPAWNS -> player.getInventory().setItem(0, setwaitinglobby);
            case BLUE_TEAM_SPAWNS -> player.getInventory().setItem(0, red);
            case SHEEP_SPAWNS -> player.getInventory().setItem(0, blue);
        }
        SetupStep previous = step.previous();
        session.step = previous;
        if (previous != null) player.sendMessage(Main.color(MsgCache.get("Arena.Setup.NextStep").replace("%step%", MsgCache.get(previous.getStepName()))));
        player.getInventory().setItem(8, leaveSetup);
    }

    public void checkStep(Player player) {
        UUID uuid = player.getUniqueId();
        SessionData session = sessions.get(uuid);
        SetupStep step = session.step;

        boolean done = switch (step) {
            case MAP_REGION -> session.temp.pos1 != null && session.temp.pos2 != null;
            case LOBBY_REGION -> session.temp.waitingPos1 != null && session.temp.waitingPos2 != null;
            case LOBBY_SPAWN -> session.temp.waitingLobby != null;
            case RED_TEAM_SPAWNS -> session.temp.redTeamSpawns.size() >= session.temp.size / 2;
            case BLUE_TEAM_SPAWNS -> session.temp.blueTeamSpawns.size() >= session.temp.size / 2;
            case SHEEP_SPAWNS -> !session.temp.redSheepSpawns.isEmpty() && !session.temp.blueSheepSpawns.isEmpty();
        };

        if(!done)return;
        SetupStep next = step.next();

        if(next != null) {
            session.step = next;
            giveForNext(player, next);
            player.sendMessage(Main.color(MsgCache.get("Arena.Setup.NextStep").replace("%step%", MsgCache.get(next.getStepName()))));
        }
    }

    public static boolean isInSetup(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public static boolean isSetupComplete(Arena.Temp t) {
        return t.pos1 != null && t.pos2 != null
                && t.waitingPos1 != null && t.waitingPos2 != null
                && t.waitingLobby != null
                && t.redTeamSpawns.size() >= t.size / 2
                && t.blueTeamSpawns.size() >= t.size / 2
                && !t.redSheepSpawns.isEmpty()
                && !t.blueSheepSpawns.isEmpty();
    }

}
