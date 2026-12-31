package xyz.jpenilla.squaremap.common.command.commands;

import com.google.inject.Inject;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.incendo.cloud.context.CommandContext;
import xyz.jpenilla.squaremap.common.command.CommandWorldResolver;
import xyz.jpenilla.squaremap.common.command.Commander;
import xyz.jpenilla.squaremap.common.command.Commands;
import xyz.jpenilla.squaremap.common.command.SquaremapCommand;
import xyz.jpenilla.squaremap.common.config.Messages;
import xyz.jpenilla.squaremap.common.util.text.Components;
import xyz.jpenilla.squaremap.common.world.MapWorldInternal;

import static org.incendo.cloud.minecraft.extras.RichDescription.richDescription;
import static xyz.jpenilla.squaremap.common.command.argument.parser.MapWorldParser.mapWorldParser;

/**
 * Bolomap: forgets which chunks of a world the map has drawn, so they are drawn again as the
 * server loads them.
 *
 * <p>This is the gradual counterpart of {@code fullrender}: nothing is deleted, the existing
 * tiles stay on the map until they are replaced, and the work is spread over the background
 * render instead of running as one long job.</p>
 */
@DefaultQualifier(NonNull.class)
public final class RedrawCommand extends SquaremapCommand {
    @Inject
    private RedrawCommand(final Commands commands) {
        super(commands);
    }

    @Override
    public void register() {
        this.commands.registerSubcommand(builder ->
            builder.literal("redraw")
                .optional("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.REDRAW_COMMAND_DESCRIPTION))
                .permission(permission("command.redraw"))
                .handler(this::executeRedraw));
    }

    private void executeRedraw(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);

        final int regions = world.forgetDrawnChunks();
        if (regions < 0) {
            sender.sendMessage(Messages.REDRAW_NOT_ENABLED.withPlaceholders(Components.worldPlaceholder(world)));
            return;
        }

        final int queued = world.queueLoadedChunksAroundPlayers();
        sender.sendMessage(Messages.REDRAW_STARTED.withPlaceholders(
            Components.worldPlaceholder(world),
            Components.placeholder("chunks", queued)
        ));
    }
}
