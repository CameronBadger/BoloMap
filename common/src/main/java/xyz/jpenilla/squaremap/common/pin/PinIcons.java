package xyz.jpenilla.squaremap.common.pin;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.Registry;
import xyz.jpenilla.squaremap.common.Logging;

/**
 * Bolomap: the shared library of icons a pin can use.
 *
 * <p>Every PNG in the web directory's {@code images/pin} folder is an icon, named after its
 * file. The folder ships with a set and is refreshed from the jar on startup, but any extra
 * PNG dropped in there is picked up as well, so the library can be extended without a
 * code change.</p>
 */
@DefaultQualifier(NonNull.class)
public final class PinIcons {
    public static final String DIRECTORY = "images/pin";
    private static final String KEY_PREFIX = "bolomap-pin_";

    private static volatile List<String> names = List.of();

    private PinIcons() {
    }

    /**
     * The icon key a marker uses for this icon name.
     *
     * @param name the icon's name
     * @return the key
     */
    public static Key key(final String name) {
        return Key.of(KEY_PREFIX + name);
    }

    /**
     * The names of every icon the library holds, sorted, as the commands offer them.
     *
     * @return the names
     */
    public static List<String> names() {
        return names;
    }

    public static boolean has(final String name) {
        return names.contains(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Reads the icon folder and registers each image, replacing whatever was registered before.
     *
     * @param webDirectory the web directory
     * @param registry     the icon registry
     */
    public static void register(final Path webDirectory, final Registry<BufferedImage> registry) {
        final Path directory = webDirectory.resolve(DIRECTORY);
        if (!Files.isDirectory(directory)) {
            Logging.logger().warn("No pin icon folder at '{}'; pins will have no icons to choose from", directory);
            names = List.of();
            return;
        }
        final List<String> found = new java.util.ArrayList<>();
        try (final Stream<Path> files = Files.list(directory)) {
            for (final Path file : files.sorted().toList()) {
                final String fileName = file.getFileName().toString();
                if (!fileName.toLowerCase(Locale.ROOT).endsWith(".png")) {
                    continue;
                }
                final String name = fileName.substring(0, fileName.length() - 4).toLowerCase(Locale.ROOT);
                final @Nullable BufferedImage image = readImage(file);
                if (image == null) {
                    continue;
                }
                final Key key = key(name);
                if (registry.hasEntry(key)) {
                    registry.unregister(key);
                }
                registry.register(key, image);
                found.add(name);
            }
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to read the pin icon folder '{}'", directory, ex);
        }
        names = List.copyOf(found);
        Logging.logger().info("Registered {} pin icon(s)", found.size());
    }

    private static @Nullable BufferedImage readImage(final Path file) {
        try {
            final @Nullable BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) {
                Logging.logger().warn("Pin icon '{}' is not a readable image", file);
            }
            return image;
        } catch (final IOException ex) {
            Logging.logger().warn("Failed to read pin icon '{}'", file, ex);
            return null;
        }
    }
}
