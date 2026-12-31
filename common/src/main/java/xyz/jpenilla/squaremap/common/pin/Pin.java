package xyz.jpenilla.squaremap.common.pin;

import java.util.UUID;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;

/**
 * Bolomap: a named place a player has put on the map.
 *
 * @param name      the label, as typed, and the way the pin is named in commands
 * @param icon      the icon's name, one of the files in the web directory's {@code images/pin}
 * @param x         block x
 * @param y         block y, kept for the tooltip rather than for drawing
 * @param z         block z
 * @param owner     the player who placed it, or null when the console did
 * @param ownerName the owner's name when it was placed, for showing without a lookup
 * @param created   when it was placed, epoch milliseconds
 */
@DefaultQualifier(NonNull.class)
public record Pin(
    String name,
    String icon,
    int x,
    int y,
    int z,
    @Nullable UUID owner,
    String ownerName,
    long created
) {
    /**
     * The key a pin is stored and looked up under: its name, case ignored.
     *
     * @param name a pin name
     * @return the key
     */
    public static String key(final String name) {
        return name.toLowerCase(java.util.Locale.ROOT);
    }

    public String key() {
        return key(this.name);
    }

    /**
     * Whether a player may edit this pin without the permission to touch other people's.
     *
     * @param player the player's unique id, or null for the console
     * @return whether they own it
     */
    public boolean ownedBy(final @Nullable UUID player) {
        return player != null && player.equals(this.owner);
    }
}
