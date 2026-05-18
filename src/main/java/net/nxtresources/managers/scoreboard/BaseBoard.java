package net.nxtresources.managers.scoreboard;

import net.kyori.adventure.text.Component;
import net.nxtresources.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.UUID;

public abstract class BaseBoard {
    ScoreboardManager sbm;
    Scoreboard sb;
    Objective obj;
    Player player;
    String[] ENTRIES = {"§0", "§1", "§2", "§3", "§4", "§5", "§6", "§7", "§8", "§9", "§a", "§b", "§c", "§d", "§e", "§f"};

    public BaseBoard() {
        this.sbm = Bukkit.getScoreboardManager();
        this.sb = sbm.getNewScoreboard();
        this.obj = sb.registerNewObjective("fsw_" + UUID.randomUUID().toString().substring(0, 6), Criteria.DUMMY, Component.text("Fancy SheepWars"));
        this.obj.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    public synchronized void line(int score, String prefix, String suffix) {
        var line = "line" + score;
        var entry = ENTRIES[score];

        Team team = sb.getTeam(line);
        if(team == null) {
            team = sb.registerNewTeam(line);
            team.addEntry(entry);
        }
        team.prefix(Main.color(prefix));
        team.suffix(Main.color(suffix));
        obj.getScore(entry).setScore(score);
    }

    public void title(Component content) {
        obj.displayName(content);
    }

    /*public void set(Player player){
        this.player = player;
        task=Bukkit.getScheduler().runTask(Main.getInstance(), () -> player.setScoreboard(this.sb));
    }*/
    public void set(Player player) {
        if(player == null || !player.isOnline()) return;
        this.player = player;
        player.setScoreboard(this.sb);
    }

    public abstract void build(Player player);
    public abstract void update(Player player);

}
