package net.nxtresources.managers;

import net.nxtresources.Main;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;
import org.bukkit.util.Vector;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.stream.IntStream;
import java.util.zip.*;

public final class WorldMgr {
    private static final WorldMgr inst = new WorldMgr();
    public static WorldMgr getInst() { return inst; }
    private WorldMgr() {}

    private static final int MAGIC = 0x46535704; // "FSW" + format version 4
    private static final long BUDGET_NS = 3_000_000L; // main-thread time per tick, shared by ALL arenas
    private static final Path ARENA_DIR = Path.of("plugins", "FancySheepWars", "Arenas");

    /** One block to place. Always runs on the main thread. */
    private interface Step { void run() throws Exception; }
    private record Job(String name, Iterator<Step> steps, List<Chunk> tickets, long start) {}

    private final Queue<Job> jobs = new ArrayDeque<>(); // main thread only
    private boolean started;

    /** A box of blocks, numbered layer by layer (x, then z, then y). */
    private record Region(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ) {
        static Region of(BlockVector a, BlockVector b) {
            Vector min = Vector.getMinimum(a, b), max = Vector.getMaximum(a, b);
            return new Region(min.getBlockX(), min.getBlockY(), min.getBlockZ(), max.getBlockX() - min.getBlockX() + 1,
                    max.getBlockY() - min.getBlockY() + 1, max.getBlockZ() - min.getBlockZ() + 1);
        }
        int volume() { return Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ); }
        int x(int i) { return minX + i % sizeX; }
        int y(int i) { return minY + i / sizeX / sizeZ; }
        int z(int i) { return minZ + i / sizeX % sizeZ; }
        int index(int x, int y, int z) { return ((y - minY) * sizeZ + z - minZ) * sizeX + x - minX; }
        boolean contains(int x, int y, int z) {
            return x >= minX && x < minX + sizeX && y >= minY && y < minY + sizeY && z >= minZ && z < minZ + sizeZ;
        }
    }

    // ─── SAVE (call on the main thread) ──────────────────────────────────

    public void saveAsync(World wrld, String arName, BlockVector pos1, BlockVector pos2) {
        Region r = Region.of(pos1, pos2);
        int cx0 = r.minX >> 4, cz0 = r.minZ >> 4;
        var snapshots = new ChunkSnapshot[(r.minX + r.sizeX - 1 >> 4) - cx0 + 1][(r.minZ + r.sizeZ - 1 >> 4) - cz0 + 1];
        var tiles = new HashMap<Integer, byte[]>();
        try {
            for (int cx = 0; cx < snapshots.length; cx++)
                for (int cz = 0; cz < snapshots[cx].length; cz++) {
                    Chunk chunk = wrld.getChunkAt(cx0 + cx, cz0 + cz);
                    snapshots[cx][cz] = chunk.getChunkSnapshot(false, false, false, false); // blocks only
                    for (BlockState tile : chunk.getTileEntities(false))
                        if (r.contains(tile.getX(), tile.getY(), tile.getZ()))
                            tiles.put(r.index(tile.getX(), tile.getY(), tile.getZ()), saveTile(tile.getLocation()));
                }
        } catch (IOException e) {
            Main.getInstance().getLogger().log(Level.SEVERE, "ArenaSave failed: " + arName, e);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(Main.getInstance(), () -> {
            try {
                write(arName, r, snapshots, tiles);
            } catch (Exception e) {
                Main.getInstance().getLogger().log(Level.SEVERE, "ArenaSave failed: " + arName, e);
            }
        });

        for (GameRule<Boolean> rule : List.of(
                GameRules.SPAWN_MOBS, GameRules.ADVANCE_WEATHER, GameRules.ADVANCE_TIME, GameRules.SPAWN_PHANTOMS,
                GameRules.BLOCK_DROPS, GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, GameRules.ENTITY_DROPS,
                GameRules.LOCATOR_BAR, GameRules.MOB_DROPS, GameRules.SHOW_ADVANCEMENT_MESSAGES,
                GameRules.SPREAD_VINES, GameRules.NATURAL_HEALTH_REGENERATION))
            wrld.setGameRule(rule, false);
        wrld.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
    }

    // ─── RESTORE / CLEAR ─────────────────────────────────────────────────

    public void toWrld(World wrld, String arName) {
        Bukkit.getScheduler().runTaskAsynchronously(Main.getInstance(), () -> {
            try {
                read(wrld, arName);
            } catch (Exception e) {
                Main.getInstance().getLogger().log(Level.SEVERE, "ArenaLoad failed: " + arName, e);
            }
        });
    }

    public void rmLobby(World wrld, BlockVector pos1, BlockVector pos2) {
        Region r = Region.of(pos1, pos2);
        BlockData air = Material.AIR.createBlockData();
        enqueue("Lobby removal", wrld, r, IntStream.range(0, r.volume()).mapToObj(i -> setBlock(wrld, r, i, air)).iterator());
    }

    // ─── MAIN-THREAD QUEUE ───────────────────────────────────────────────

    /** Loads the chunks async, keeps them loaded with tickets, then queues the steps. */
    private void enqueue(String name, World wrld, Region r, Iterator<Step> steps) {
        Main plugin = Main.getInstance();
        Bukkit.getScheduler().runTask(plugin, () -> {
            var job = new Job(name, steps, new ArrayList<>(), System.currentTimeMillis());
            var loads = new ArrayList<CompletableFuture<Void>>();
            for (int cx = r.minX >> 4; cx <= r.minX + r.sizeX - 1 >> 4; cx++)
                for (int cz = r.minZ >> 4; cz <= r.minZ + r.sizeZ - 1 >> 4; cz++)
                    loads.add(wrld.getChunkAtAsync(cx, cz).thenAccept(chunk -> {
                        if (chunk.addPluginChunkTicket(plugin)) job.tickets.add(chunk);
                    }));
            CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).whenComplete((_, _) -> jobs.add(job));

            if (started) return;
            started = true;
            Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        });
    }

    /** Takes one step from each job in turn until this tick's budget is used up. */
    private void tick() {
        long tickStart = System.nanoTime();
        while (!jobs.isEmpty() && System.nanoTime() - tickStart < BUDGET_NS) {
            Job job = jobs.remove();
            try {
                if (job.steps.hasNext()) {
                    job.steps.next().run();
                    jobs.add(job);
                    continue;
                }
                Main.getInstance().getLogger().info(job.name + " done in " + (System.currentTimeMillis() - job.start) + "ms");
            } catch (Exception e) { // drop only the broken job, the other arenas go on
                Main.getInstance().getLogger().log(Level.SEVERE, job.name + " failed", e);
            }
            job.tickets.forEach(chunk -> chunk.removePluginChunkTicket(Main.getInstance()));
        }
    }

    private static Step setBlock(World wrld, Region r, int i, BlockData data) {
        return () -> wrld.getBlockAt(r.x(i), r.y(i), r.z(i)).setBlockData(data, false);
    }

    // ─── TILE ENTITIES (signs, banners, heads, containers...) ────────────

    private static byte[] saveTile(Location loc) throws IOException {
        Structure structure = Bukkit.getStructureManager().createStructure();
        structure.fill(loc, new BlockVector(1, 1, 1), false);
        var out = new ByteArrayOutputStream();
        Bukkit.getStructureManager().saveStructure(out, structure);
        return out.toByteArray();
    }

    private static void loadTile(Location loc, byte[] data) throws IOException {
        Structure structure = Bukkit.getStructureManager().loadStructure(new ByteArrayInputStream(data));
        structure.getPalettes().getFirst().getBlocks().getFirst().copy(loc).update(true, false);
    }

    // ─── FILE (async) ────────────────────────────────────────────────────

    /** Format: region, runs of equal blocks as [palette id, (state string if the id is new), length], tile entities. */
    private static void write(String arName, Region r, ChunkSnapshot[][] snapshots, Map<Integer, byte[]> tiles) throws IOException {
        Files.createDirectories(ARENA_DIR);
        try (var out = new DataOutputStream(new BufferedOutputStream(
                new DeflaterOutputStream(Files.newOutputStream(ARENA_DIR.resolve(arName + ".dat"))), 1 << 16))) {
            for (int v : new int[]{MAGIC, r.minX, r.minY, r.minZ, r.sizeX, r.sizeY, r.sizeZ}) out.writeInt(v);

            var palette = new HashMap<BlockData, Integer>();
            for (int i = 0, end, volume = r.volume(); i < volume; i = end) {
                BlockData data = blockAt(snapshots, r, i);
                end = i + 1;
                while (end < volume && blockAt(snapshots, r, end).equals(data)) end++;

                Integer id = palette.putIfAbsent(data, palette.size());
                writeVarInt(out, id != null ? id : palette.size() - 1);
                if (id == null) out.writeUTF(data.getAsString());
                writeVarInt(out, end - i);
            }
            out.writeInt(tiles.size());
            for (var tile : tiles.entrySet()) {
                out.writeInt(tile.getKey());
                out.writeInt(tile.getValue().length);
                out.write(tile.getValue());
            }
        }
    }

    private static BlockData blockAt(ChunkSnapshot[][] snapshots, Region r, int i) {
        int x = r.x(i), z = r.z(i);
        return snapshots[(x >> 4) - (r.minX >> 4)][(z >> 4) - (r.minZ >> 4)].getBlockData(x & 15, r.y(i), z & 15);
    }

    private void read(World wrld, String arName) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(
                new InflaterInputStream(Files.newInputStream(ARENA_DIR.resolve(arName + ".dat"))), 1 << 16))) {
            if (in.readInt() != MAGIC) throw new IOException("Old arena file format, save the arena again");
            var r = new Region(in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt());

            var palette = new ArrayList<BlockData>();
            var steps = new ArrayList<Step>();
            for (int i = 0, end, volume = r.volume(); i < volume; i = end) {
                int id = readVarInt(in);
                if (id == palette.size()) palette.add(Bukkit.createBlockData(in.readUTF()));
                end = i + readVarInt(in);
                BlockData data = palette.get(id);
                if (data.getMaterial().isAir()) continue; // air is only a gap, never placed
                for (int j = i; j < end; j++) steps.add(setBlock(wrld, r, j, data));
            }
            for (int n = in.readInt(); n > 0; n--) { // after the blocks
                int i = in.readInt();
                byte[] data = in.readNBytes(in.readInt());
                steps.add(() -> loadTile(new Location(wrld, r.x(i), r.y(i), r.z(i)), data));
            }
            enqueue(arName + " restore", wrld, r, steps.iterator());
        }
    }

    private static void writeVarInt(DataOutput out, int v) throws IOException {
        for (; (v & ~0x7F) != 0; v >>>= 7) out.writeByte(v & 0x7F | 0x80);
        out.writeByte(v);
    }

    private static int readVarInt(DataInput in) throws IOException {
        int result = 0, shift = 0, b;
        while (((b = in.readUnsignedByte()) & 0x80) != 0) { result |= (b & 0x7F) << shift; shift += 7; }
        return result | b << shift;
    }
}