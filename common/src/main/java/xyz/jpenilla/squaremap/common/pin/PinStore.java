package xyz.jpenilla.squaremap.common.pin;

import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import xyz.jpenilla.squaremap.common.Logging;
import xyz.jpenilla.squaremap.common.util.Json;

/**
 * Bolomap: one world's pins, held in memory and kept in
 * {@code bolomap/data/&lt;world&gt;/pins.json}.
 *
 * <p>Pins are named, and a name is unique within a world with case ignored, so a player can
 * refer to one by typing its name. Order is the order they were added, which is the order the
 * list command prints.</p>
 */
@DefaultQualifier(NonNull.class)
public final class PinStore {
    public static final String FILE_NAME = "pins.json";

    private final Path file;
    private final Map<String, Pin> pins = new LinkedHashMap<>();

    private PinStore(final Path file) {
        this.file = file;
    }

    public static PinStore load(final Path file) {
        final PinStore store = new PinStore(file);
        store.read();
        return store;
    }

    /**
     * Adds a pin, unless the world already has one of that name.
     *
     * @param pin the pin
     * @return true if it was added, false if the name is taken
     */
    public synchronized boolean add(final Pin pin) {
        if (this.pins.containsKey(pin.key())) {
            return false;
        }
        this.pins.put(pin.key(), pin);
        return true;
    }

    /**
     * Removes the pin of this name.
     *
     * @param name the name, case ignored
     * @return the pin removed, or null if the world has none of that name
     */
    public synchronized @Nullable Pin remove(final String name) {
        return this.pins.remove(Pin.key(name));
    }

    /**
     * Replaces a pin, keeping its place in the list. The new pin may have a different name,
     * as long as no other pin already holds it.
     *
     * @param existing the pin to replace, which must be the one the store holds
     * @param updated  the pin to put in its place
     * @return true if it was replaced, false if the new name belongs to another pin
     */
    public synchronized boolean replace(final Pin existing, final Pin updated) {
        if (!existing.key().equals(updated.key()) && this.pins.containsKey(updated.key())) {
            return false;
        }
        // Rebuild in order, so renaming does not move a pin to the end of the list.
        final Map<String, Pin> rebuilt = new LinkedHashMap<>(this.pins.size());
        for (final Map.Entry<String, Pin> entry : this.pins.entrySet()) {
            if (entry.getKey().equals(existing.key())) {
                rebuilt.put(updated.key(), updated);
            } else {
                rebuilt.put(entry.getKey(), entry.getValue());
            }
        }
        this.pins.clear();
        this.pins.putAll(rebuilt);
        return true;
    }

    public synchronized @Nullable Pin get(final String name) {
        return this.pins.get(Pin.key(name));
    }

    public synchronized List<Pin> all() {
        return List.copyOf(this.pins.values());
    }

    public synchronized int size() {
        return this.pins.size();
    }

    /**
     * Writes the pins to disk, replacing the file atomically. A world with no pins has its
     * file removed rather than left holding an empty list.
     */
    public synchronized void save() {
        try {
            if (this.pins.isEmpty()) {
                Files.deleteIfExists(this.file);
                return;
            }
            Json.write(this.file, new ArrayList<>(this.pins.values()));
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to write pins to '{}'", this.file, ex);
        }
    }

    private synchronized void read() {
        if (!Files.isRegularFile(this.file)) {
            return;
        }
        final @Nullable List<Pin> loaded;
        try (final BufferedReader reader = Files.newBufferedReader(this.file)) {
            loaded = Json.gson().fromJson(reader, new TypeToken<List<Pin>>() {}.getType());
        } catch (final JsonIOException | JsonSyntaxException | IOException ex) {
            Logging.logger().warn("Failed to read pins from '{}'; starting with none", this.file, ex);
            return;
        }
        if (loaded == null) {
            Logging.logger().warn("Failed to read pins from '{}' (empty or corrupted file); starting with none", this.file);
            return;
        }
        for (final @Nullable Pin pin : loaded) {
            if (pin == null || pin.name() == null || pin.icon() == null) {
                Logging.logger().warn("Skipping a malformed pin in '{}'", this.file);
                continue;
            }
            this.pins.putIfAbsent(pin.key(), pin);
        }
    }
}
