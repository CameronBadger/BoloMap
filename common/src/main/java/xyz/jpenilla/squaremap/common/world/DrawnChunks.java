package xyz.jpenilla.squaremap.common.world;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import xyz.jpenilla.squaremap.common.Logging;
import xyz.jpenilla.squaremap.common.coordinate.ChunkCoordinate;
import xyz.jpenilla.squaremap.common.coordinate.RegionCoordinate;
import xyz.jpenilla.squaremap.common.util.FileUtil;

/**
 * Bolomap: a record of which chunks the map has already drawn, kept per world.
 *
 * <p>Upstream only queues a chunk for the background render when it changes or when the server
 * generates it for the first time. Terrain that already existed when the map was installed is
 * therefore never drawn without a manual full or radius render. This record lets the map tell
 * those chunks apart from ones it has drawn, so a chunk it has never drawn can be queued the
 * first time the server loads it.</p>
 *
 * <p>One bit per chunk, grouped by region, so a fully drawn region costs 128 bytes plus its key.
 * Bits are indexed as {@code (x & 31) * 32 + (z & 31)}, matching the render plan's layout.</p>
 */
@DefaultQualifier(NonNull.class)
public final class DrawnChunks {
    public static final String FILE_NAME = "drawn_chunks.bin";
    private static final int MAGIC = 0x424D4443; // "BMDC"
    private static final int VERSION = 1;
    private static final int LONGS_PER_REGION = 16; // 1024 bits

    private final Path file;
    private final Map<Long, long[]> regions = new HashMap<>();
    private boolean dirty;

    private DrawnChunks(final Path file) {
        this.file = file;
    }

    public static DrawnChunks load(final Path file) {
        final DrawnChunks store = new DrawnChunks(file);
        store.read();
        return store;
    }

    private static long key(final int regionX, final int regionZ) {
        return ((long) regionX << 32) | (regionZ & 0xFFFFFFFFL);
    }

    private static int bit(final int chunkX, final int chunkZ) {
        return (chunkX & 31) * 32 + (chunkZ & 31);
    }

    /**
     * Returns whether the map has drawn this chunk since the record was created.
     *
     * @param chunk the chunk
     * @return {@code true} if it has been drawn
     */
    public synchronized boolean drawn(final ChunkCoordinate chunk) {
        final long @Nullable [] words = this.regions.get(key(chunk.getRegionX(), chunk.getRegionZ()));
        if (words == null) {
            return false;
        }
        final int index = bit(chunk.x(), chunk.z());
        return (words[index >> 6] & (1L << (index & 63))) != 0;
    }

    /**
     * Records every chunk of a region that a render has just drawn in full.
     *
     * @param region the region
     * @param chunks the region's drawn chunks, indexed as the render plan indexes them
     * @return {@code true} if this added anything the record did not already hold
     */
    public synchronized boolean markDrawn(final RegionCoordinate region, final BitSet chunks) {
        if (chunks.isEmpty()) {
            return false;
        }
        final long[] words = this.regions.computeIfAbsent(key(region.x(), region.z()), $ -> new long[LONGS_PER_REGION]);
        final long[] added = chunks.toLongArray();
        boolean changed = false;
        for (int i = 0; i < added.length && i < LONGS_PER_REGION; i++) {
            final long merged = words[i] | added[i];
            if (merged != words[i]) {
                words[i] = merged;
                changed = true;
            }
        }
        if (changed) {
            this.dirty = true;
        }
        return changed;
    }

    /**
     * Forgets every chunk the record holds, so each one counts as never drawn again.
     *
     * @return the number of regions the record held
     */
    public synchronized int clear() {
        final int regions = this.regions.size();
        if (regions > 0) {
            this.regions.clear();
            this.dirty = true;
        }
        return regions;
    }

    public synchronized boolean dirty() {
        return this.dirty;
    }

    /**
     * Writes the record to disk, replacing the file atomically. Does nothing if nothing changed
     * since the last write.
     */
    public synchronized void save() {
        if (!this.dirty) {
            return;
        }
        try {
            FileUtil.atomicWrite(this.file, tmp -> {
                try (final OutputStream out = Files.newOutputStream(tmp);
                     final DataOutputStream data = new DataOutputStream(new BufferedOutputStream(out))) {
                    data.writeInt(MAGIC);
                    data.writeInt(VERSION);
                    data.writeInt(this.regions.size());
                    for (final Map.Entry<Long, long[]> entry : this.regions.entrySet()) {
                        data.writeLong(entry.getKey());
                        for (final long word : entry.getValue()) {
                            data.writeLong(word);
                        }
                    }
                }
            });
            this.dirty = false;
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to write the drawn chunk record to '{}'", this.file, ex);
        }
    }

    private synchronized void read() {
        if (!Files.isRegularFile(this.file)) {
            return;
        }
        try (final DataInputStream data = new DataInputStream(new BufferedInputStream(Files.newInputStream(this.file)))) {
            if (data.readInt() != MAGIC) {
                Logging.logger().warn("Ignoring the drawn chunk record at '{}': not a Bolomap record", this.file);
                return;
            }
            final int version = data.readInt();
            if (version != VERSION) {
                Logging.logger().warn("Ignoring the drawn chunk record at '{}': version {} is not version {}", this.file, version, VERSION);
                return;
            }
            final int count = data.readInt();
            if (count < 0) {
                throw new IOException("Negative region count " + count);
            }
            for (int i = 0; i < count; i++) {
                final long key = data.readLong();
                final long[] words = new long[LONGS_PER_REGION];
                for (int w = 0; w < LONGS_PER_REGION; w++) {
                    words[w] = data.readLong();
                }
                this.regions.put(key, words);
            }
        } catch (final EOFException ex) {
            Logging.logger().warn("The drawn chunk record at '{}' is truncated; starting a new one", this.file);
            this.regions.clear();
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to read the drawn chunk record at '{}'; starting a new one", this.file, ex);
            this.regions.clear();
        }
    }
}
