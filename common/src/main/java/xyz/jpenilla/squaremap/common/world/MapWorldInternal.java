package xyz.jpenilla.squaremap.common.world;

import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelData;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import xyz.jpenilla.squaremap.api.LayerProvider;
import xyz.jpenilla.squaremap.api.MapWorld;
import xyz.jpenilla.squaremap.api.Registry;
import xyz.jpenilla.squaremap.api.WorldIdentifier;
import xyz.jpenilla.squaremap.common.Logging;
import xyz.jpenilla.squaremap.common.SquaremapDirectories;
import xyz.jpenilla.squaremap.common.api.LayerRegistry;
import xyz.jpenilla.squaremap.common.config.ConfigManager;
import xyz.jpenilla.squaremap.common.config.WorldAdvanced;
import xyz.jpenilla.squaremap.common.config.WorldConfig;
import xyz.jpenilla.squaremap.common.coordinate.ChunkCoordinate;
import xyz.jpenilla.squaremap.common.coordinate.RegionCoordinate;
import xyz.jpenilla.squaremap.common.render.RenderFactory;
import xyz.jpenilla.squaremap.common.render.RenderScheduler;
import xyz.jpenilla.squaremap.common.render.output.RegionImage;
import xyz.jpenilla.squaremap.common.render.output.RegionImageSaveQueue;
import xyz.jpenilla.squaremap.common.render.scanning.BiomeColorTables;
import xyz.jpenilla.squaremap.common.pin.Pin;
import xyz.jpenilla.squaremap.common.pin.PinStore;
import xyz.jpenilla.squaremap.common.render.scanning.BlockColors;
import xyz.jpenilla.squaremap.common.util.FileUtil;
import xyz.jpenilla.squaremap.common.util.Json;
import xyz.jpenilla.squaremap.common.util.concurrent.BackgroundExecutor;
import xyz.jpenilla.squaremap.common.util.concurrent.Threads;
import xyz.jpenilla.squaremap.common.visibilitylimit.VisibilityLimitImpl;
import xyz.jpenilla.squaremap.common.web.TileChangeLog;
import xyz.jpenilla.squaremap.common.web.WebJsonStore;
import xyz.jpenilla.squaremap.common.world.layer.PinLayer;
import xyz.jpenilla.squaremap.common.world.layer.SpawnIconLayer;
import xyz.jpenilla.squaremap.common.world.layer.WorldBorderLayer;

@DefaultQualifier(NonNull.class)
public abstract class MapWorldInternal implements MapWorld {
    private static final String DIRTY_CHUNKS_FILE_NAME = "dirty_chunks.json";
    private static final Map<WorldIdentifier, LayerRegistry> LAYER_REGISTRIES = new HashMap<>();

    private final ServerLevel level;
    private final WorldConfig worldConfig;
    private final WorldAdvanced advancedWorldConfig;
    private final Path dataPath;
    private final Path tilesPath;
    private final BackgroundExecutor backgroundExecutor;
    private final TileChangeLog tileChangeLog;
    private final RegionImageSaveQueue regionImageSaveQueue;
    private final SnapshotRequests snapshotRequests = new SnapshotRequests(1);
    private final RenderScheduler renderScheduler;
    private final Set<ChunkCoordinate> modifiedChunks = ConcurrentHashMap.newKeySet();
    // Bolomap: which chunks the map has drawn, so chunks that predate the map can be found.
    private final @Nullable DrawnChunks drawnChunks;
    private volatile boolean drawnChunksSaveScheduled;
    // Bolomap: the pins players have placed in this world.
    private final PinStore pins;
    private final BlockColors blockColors;
    private final BiomeColorTables biomeColorTables;
    private final VisibilityLimitImpl visibilityLimit;
    private volatile long lastReset = -1;

    protected MapWorldInternal(
        final ServerLevel level,
        final RenderFactory renderFactory,
        final SquaremapDirectories directories,
        final ConfigManager configManager,
        final WebJsonStore jsonStore
    ) {
        this.level = level;

        this.worldConfig = configManager.worldConfig(level);
        this.advancedWorldConfig = configManager.worldAdvanced(level);

        this.blockColors = new BlockColors(this.advancedWorldConfig);
        this.biomeColorTables = BiomeColorTables.create(level, this.advancedWorldConfig);

        this.dataPath = directories.getAndCreateDataDirectory(level);
        this.tilesPath = directories.getAndCreateTilesDirectory(level);

        this.backgroundExecutor = new BackgroundExecutor(Threads.name("background", WorldIdentifiers.identifier(level)));
        this.tileChangeLog = TileChangeLog.create(jsonStore, this.tilesPath.resolve(TileChangeLog.FILE_NAME), this.backgroundExecutor);
        this.regionImageSaveQueue = RegionImageSaveQueue.create(level, this.worldConfig.IMAGE_SAVING, this.tilesPath, this.tileChangeLog::record);

        this.layerRegistry(); // init the layer registry
        if (this.config().SPAWN_MARKER_ICON_ENABLED) {
            this.layerRegistry().register(SpawnIconLayer.KEY, new SpawnIconLayer(this));
        }
        if (this.config().WORLDBORDER_MARKER_ENABLED) {
            this.layerRegistry().register(WorldBorderLayer.KEY, new WorldBorderLayer(this));
        }

        // Bolomap: load the pins before the layer that draws them is registered.
        this.pins = PinStore.load(this.dataPath.resolve(PinStore.FILE_NAME));
        if (this.config().PINS_ENABLED) {
            this.layerRegistry().register(PinLayer.KEY, new PinLayer(this.pins, this.worldConfig));
        }

        this.visibilityLimit = new VisibilityLimitImpl(this);
        this.visibilityLimit.load(this.config().VISIBILITY_LIMITS);

        this.deserializeDirtyChunks();

        // Bolomap: only kept when the map is allowed to draw chunks it has never drawn.
        this.drawnChunks = this.worldConfig.BACKGROUND_RENDER.enabled && this.worldConfig.DRAW_UNDRAWN_CHUNKS_ON_LOAD
            ? DrawnChunks.load(this.dataPath.resolve(DrawnChunks.FILE_NAME))
            : null;

        this.renderScheduler = RenderScheduler.create(this, renderFactory);
    }

    @Override
    public Registry<LayerProvider> layerRegistry() {
        return LAYER_REGISTRIES.computeIfAbsent(this.identifier(), $ -> new LayerRegistry());
    }

    @Override
    public WorldIdentifier identifier() {
        return WorldIdentifiers.identifier(this.level);
    }

    public RenderScheduler renderScheduler() {
        return this.renderScheduler;
    }

    public SnapshotRequests snapshotRequests() {
        return this.snapshotRequests;
    }

    public Path dataPath() {
        return this.dataPath;
    }

    /**
     * Get the map visibility limit of the world. Only these regions are drawn,
     * even if more chunks exist on disk.
     *
     * @return The visibility limit.
     */
    //@Override
    public VisibilityLimitImpl visibilityLimit() {
        return this.visibilityLimit;
    }

    public BiomeColorTables biomeColorTables() {
        return this.biomeColorTables;
    }

    public BlockColors blockColors() {
        return this.blockColors;
    }

    public WorldConfig config() {
        return this.worldConfig;
    }

    public WorldAdvanced advanced() {
        return this.advancedWorldConfig;
    }

    public ServerLevel serverLevel() {
        return this.level;
    }

    public Path tilesPath() {
        return this.tilesPath;
    }

    /**
     * Gets the executor for this world's background work, such as writing its web data. It is
     * shut down with the world, so the work is finished before the world's files can be reset.
     *
     * @return the executor
     */
    public BackgroundExecutor backgroundExecutor() {
        return this.backgroundExecutor;
    }

    public @Nullable BlockPos getSpawnPos() {
        final LevelData.RespawnData respawnData = this.level.getServer().getRespawnData();
        if (respawnData.dimension().equals(this.level.dimension())) {
            return respawnData.pos();
        }
        return null;
    }

    public final BlockPos getAnySpawnPos() {
        @Nullable BlockPos pos = this.getSpawnPos();
        if (pos == null) {
            pos = this.level.getServer().getRespawnData().pos();
        }
        return pos;
    }

    public void saveImage(final RegionImage image) throws InterruptedException {
        this.regionImageSaveQueue.saveImage(image);
    }

    public void chunkModified(final ChunkCoordinate coord) {
        if (!this.config().BACKGROUND_RENDER.enabled) {
            return;
        }
        if (!this.visibilityLimit().shouldRenderChunk(coord)) {
            return;
        }
        this.modifiedChunks.add(coord);
    }

    /**
     * Bolomap: called when the server loads a chunk, whether or not it just generated it.
     *
     * <p>Queues the chunk for the background render when the map has no record of ever having
     * drawn it. That covers terrain that already existed when the map was installed, which
     * upstream leaves to a manual full or radius render.</p>
     *
     * @param coord the chunk
     */
    /**
     * Bolomap: this world's pins.
     *
     * @return the store
     */
    public PinStore pins() {
        return this.pins;
    }

    /**
     * Bolomap: adds a pin and writes the world's pins to disk at once, so a crash cannot lose
     * one a player has just been told was saved.
     *
     * @param pin the pin
     * @return false if the world already has a pin of that name
     */
    public boolean addPin(final Pin pin) {
        if (!this.pins.add(pin)) {
            return false;
        }
        this.backgroundExecutor.execute(this.pins::save);
        return true;
    }

    /**
     * Bolomap: removes a pin by name and writes the world's pins to disk at once.
     *
     * @param name the name, case ignored
     * @return the pin removed, or null if there was none
     */
    public @Nullable Pin removePin(final String name) {
        final @Nullable Pin removed = this.pins.remove(name);
        if (removed != null) {
            this.backgroundExecutor.execute(this.pins::save);
        }
        return removed;
    }

    /**
     * Bolomap: replaces a pin with an edited copy and writes the world's pins to disk at once.
     *
     * @param existing the pin as it is now
     * @param updated  the pin to put in its place
     * @return false if the edit would take a name another pin already holds
     */
    public boolean updatePin(final Pin existing, final Pin updated) {
        if (!this.pins.replace(existing, updated)) {
            return false;
        }
        this.backgroundExecutor.execute(this.pins::save);
        return true;
    }

    public void chunkLoaded(final ChunkCoordinate coord) {
        final @Nullable DrawnChunks drawn = this.drawnChunks;
        if (drawn == null || drawn.drawn(coord)) {
            return;
        }
        this.chunkModified(coord);
    }

    /**
     * Bolomap: records a region's chunks as drawn, once a render has queued its image for saving.
     *
     * @param region the region
     * @param chunks the chunks drawn in full, indexed as the render plan indexes them
     */
    public void chunksDrawn(final RegionCoordinate region, final BitSet chunks) {
        final @Nullable DrawnChunks drawn = this.drawnChunks;
        if (drawn == null || !drawn.markDrawn(region, chunks)) {
            return;
        }
        this.scheduleDrawnChunksSave();
    }

    // Writes at most once every 30 seconds, so a long render does not rewrite the file per region.
    private void scheduleDrawnChunksSave() {
        if (this.drawnChunksSaveScheduled) {
            return;
        }
        this.drawnChunksSaveScheduled = true;
        this.backgroundExecutor.schedule(() -> {
            this.drawnChunksSaveScheduled = false;
            final @Nullable DrawnChunks drawn = this.drawnChunks;
            if (drawn != null) {
                drawn.save();
            }
        }, 30, TimeUnit.SECONDS);
    }

    /**
     * Bolomap: forgets which chunks the map has drawn, so the world is drawn again as the
     * server loads it. The record is written out at once, so a crash cannot undo the command.
     *
     * @return the number of regions forgotten, or -1 if this world does not keep a record
     */
    public int forgetDrawnChunks() {
        final @Nullable DrawnChunks drawn = this.drawnChunks;
        if (drawn == null) {
            return -1;
        }
        final int regions = drawn.clear();
        this.backgroundExecutor.execute(drawn::save);
        return regions;
    }

    /**
     * Bolomap: queues the chunks loaded around the world's players for the background render.
     *
     * <p>Chunks already loaded do not announce themselves again, so without this a player
     * standing still would see nothing change after forgetting the record.</p>
     *
     * @return the number of chunks queued
     */
    public int queueLoadedChunksAroundPlayers() {
        if (!this.config().BACKGROUND_RENDER.enabled) {
            return 0;
        }
        final int reach = this.level.getServer().getPlayerList().getViewDistance() + 1;
        final Set<ChunkCoordinate> queued = new HashSet<>();
        for (final ServerPlayer player : this.level.players()) {
            final ChunkPos centre = player.chunkPosition();
            for (int x = centre.x() - reach; x <= centre.x() + reach; x++) {
                for (int z = centre.z() - reach; z <= centre.z() + reach; z++) {
                    final ChunkCoordinate coord = new ChunkCoordinate(x, z);
                    if (!queued.contains(coord)
                        && this.level.getChunkSource().hasChunk(x, z)
                        && this.visibilityLimit.shouldRenderChunk(coord)) {
                        this.modifiedChunks.add(coord);
                        queued.add(coord);
                    }
                }
            }
        }
        return queued.size();
    }

    public boolean hasModifiedChunks() {
        return !this.modifiedChunks.isEmpty();
    }

    public ChunkCoordinate nextModifiedChunk() {
        final Iterator<ChunkCoordinate> it = this.modifiedChunks.iterator();
        final ChunkCoordinate coord = it.next();
        it.remove();
        return coord;
    }

    public void shutdown() {
        if (this.layerRegistry().hasEntry(PinLayer.KEY)) {
            this.layerRegistry().unregister(PinLayer.KEY);
        }
        if (this.layerRegistry().hasEntry(SpawnIconLayer.KEY)) {
            this.layerRegistry().unregister(SpawnIconLayer.KEY);
        }
        if (this.layerRegistry().hasEntry(WorldBorderLayer.KEY)) {
            this.layerRegistry().unregister(WorldBorderLayer.KEY);
        }
        this.renderScheduler.shutdown();
        this.regionImageSaveQueue.shutdown();
        if (this.drawnChunks != null) {
            this.drawnChunks.save();
        }
        this.pins.save();
        this.tileChangeLog.close();
        this.backgroundExecutor.shutdown();
        this.serializeDirtyChunks();
    }

    private void serializeDirtyChunks() {
        final Path file = this.dataPath.resolve(DIRTY_CHUNKS_FILE_NAME);
        if (this.modifiedChunks.size() > 200000) { // ~6MB
            Logging.logger().warn("Map for world '{}' has a large amount ({}) of chunks queued for background render! If this notice appears frequently, consider adjusting the background render and or update trigger settings.", this.identifier().asString(), this.modifiedChunks.size());
        }
        try {
            FileUtil.atomicWrite(file, tmp -> Files.writeString(tmp, Json.gson().toJson(this.modifiedChunks)));
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to serialize dirty chunks for world '{}' to file '{}'", this.identifier().asString(), file, ex);
        }
    }

    private void deserializeDirtyChunks() {
        final Path file = this.dataPath.resolve(DIRTY_CHUNKS_FILE_NAME);
        if (!Files.isRegularFile(file)) {
            return;
        }
        final List<ChunkCoordinate> deserialized;
        try (final BufferedReader reader = Files.newBufferedReader(file)) {
            deserialized = Json.gson().fromJson(reader, new TypeToken<List<ChunkCoordinate>>() {}.getType());
        } catch (final JsonIOException | JsonSyntaxException | IOException ex) {
            Logging.logger().warn("Failed to deserialize dirty chunks for world '{}' from file '{}'", this.identifier().asString(), file, ex);
            return;
        }
        if (deserialized == null) {
            Logging.logger().warn("Failed to deserialize dirty chunks for world '{}' from file '{}' (null result, file is corrupted or empty?)", this.identifier().asString(), file);
            return;
        }
        this.modifiedChunks.addAll(deserialized);
    }

    public void didReset() {
        this.lastReset = System.currentTimeMillis();
    }

    public long lastReset() {
        return this.lastReset;
    }

    public interface Factory {
        MapWorldInternal create(ServerLevel level);
    }
}
