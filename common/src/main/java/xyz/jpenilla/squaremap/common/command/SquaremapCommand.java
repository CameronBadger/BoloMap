package xyz.jpenilla.squaremap.common.command;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.incendo.cloud.permission.Permission;

@DefaultQualifier(NonNull.class)
public abstract class SquaremapCommand {
    protected final Commands commands;

    protected SquaremapCommand(final Commands commands) {
        this.commands = commands;
    }

    /**
     * Bolomap: the permission for a command, under the fork's own name.
     *
     * <p>squaremap's node for the same command is accepted as well, so a LuckPerms setup
     * written before the rename keeps working. Granting either allows the command; nothing
     * that was granted stops working, and nothing new is allowed that was not already.</p>
     *
     * @param node the node below the prefix, such as {@code command.fullrender}
     * @return the permission
     */
    protected static Permission permission(final String node) {
        return Permission.anyOf(
            Permission.of("bolomap." + node),
            Permission.of("squaremap." + node)
        );
    }

    public abstract void register();
}
