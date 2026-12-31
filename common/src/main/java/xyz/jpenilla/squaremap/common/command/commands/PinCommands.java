package xyz.jpenilla.squaremap.common.command.commands;

import com.google.inject.Inject;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.SuggestionProvider;
import xyz.jpenilla.squaremap.common.command.CommandWorldResolver;
import xyz.jpenilla.squaremap.common.command.Commander;
import xyz.jpenilla.squaremap.common.command.Commands;
import xyz.jpenilla.squaremap.common.command.PlayerCommander;
import xyz.jpenilla.squaremap.common.command.SquaremapCommand;
import xyz.jpenilla.squaremap.common.command.exception.CommandCompleted;
import xyz.jpenilla.squaremap.common.config.Messages;
import xyz.jpenilla.squaremap.common.pin.Pin;
import xyz.jpenilla.squaremap.common.pin.PinIcons;
import xyz.jpenilla.squaremap.common.util.text.Components;
import xyz.jpenilla.squaremap.common.world.MapWorldInternal;
import xyz.jpenilla.squaremap.common.world.layer.PinLayer;

import static org.incendo.cloud.minecraft.extras.RichDescription.richDescription;
import static xyz.jpenilla.squaremap.common.command.argument.parser.MapWorldParser.mapWorldParser;

/**
 * Bolomap: the pin commands - the places players put on the map themselves.
 *
 * <p>A pin belongs to the player who placed it. Removing someone else's needs a separate
 * permission, so ordinary players can tidy up after themselves and nobody else.</p>
 */
@DefaultQualifier(NonNull.class)
public final class PinCommands extends SquaremapCommand {
    // Enough for a town name, short enough to stay readable on the map and in chat.
    private static final int MAX_NAME_LENGTH = 48;

    @Inject
    private PinCommands(final Commands commands) {
        super(commands);
    }

    @Override
    public void register() {
        this.commands.registerSubcommand(builder ->
            builder.literal("pin")
                .literal("add")
                .required("icon", StringParser.stringParser(),
                    richDescription(Messages.PIN_ICON_ARGUMENT_DESCRIPTION),
                    SuggestionProvider.blockingStrings((context, input) -> PinIcons.names()))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_ADD_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.add"))
                .handler(this::executeAdd));

        this.commands.registerSubcommand(builder ->
            builder.literal("pin")
                .literal("remove")
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_REMOVE_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.remove"))
                .handler(this::executeRemove));

        // The name is greedy, so the world cannot simply follow it. This spelling lets the
        // console, and a player who is somewhere else, name the world explicitly.
        this.commands.registerSubcommand(builder ->
            builder.literal("pin")
                .literal("remove")
                .literal("in")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_REMOVE_IN_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.remove"))
                .handler(this::executeRemove));

        this.commands.registerSubcommand(builder ->
            builder.literal("pin")
                .literal("list")
                .optional("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_LIST_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.list"))
                .handler(this::executeList));

        this.commands.registerSubcommand(builder ->
            builder.literal("pin")
                .literal("icons")
                .commandDescription(richDescription(Messages.PIN_ICONS_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.list"))
                .handler(this::executeIcons));
    }

    private void executeAdd(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final ServerPlayer player = requirePlayer(sender);
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);

        if (!world.serverLevel().equals(player.level())) {
            throw CommandCompleted.withMessage(Messages.PIN_MUST_BE_IN_WORLD.withPlaceholders(
                Components.worldPlaceholder(world)).color(NamedTextColor.RED));
        }

        final String icon = context.<String>get("icon").toLowerCase(Locale.ROOT);
        if (!PinIcons.has(icon)) {
            throw CommandCompleted.withMessage(Messages.PIN_NO_SUCH_ICON.withPlaceholders(
                Components.placeholder("icon", icon),
                Components.placeholder("icons", String.join(", ", PinIcons.names()))
            ).color(NamedTextColor.RED));
        }

        final String name = context.<String>get("name").trim();
        checkName(name);

        if (world.pins().get(name) != null) {
            throw CommandCompleted.withMessage(Messages.PIN_NAME_TAKEN.withPlaceholders(
                Components.placeholder("name", name)).color(NamedTextColor.RED));
        }

        final BlockPos pos = player.blockPosition();
        final Pin pin = new Pin(
            name, icon, pos.getX(), pos.getY(), pos.getZ(),
            player.getUUID(), player.getGameProfile().name(), System.currentTimeMillis()
        );
        if (!world.addPin(pin)) {
            throw CommandCompleted.withMessage(Messages.PIN_NAME_TAKEN.withPlaceholders(
                Components.placeholder("name", name)).color(NamedTextColor.RED));
        }

        sender.sendMessage(Messages.PIN_ADDED.withPlaceholders(
            Components.placeholder("name", name),
            Components.placeholder("icon", icon),
            Components.placeholder("x", pos.getX()),
            Components.placeholder("y", pos.getY()),
            Components.placeholder("z", pos.getZ())
        ));
    }

    private void executeRemove(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final String name = context.<String>get("name").trim();

        final @Nullable Pin pin = world.pins().get(name);
        if (pin == null) {
            throw CommandCompleted.withMessage(Messages.PIN_NO_SUCH_PIN.withPlaceholders(
                Components.placeholder("name", name),
                Components.worldPlaceholder(world)).color(NamedTextColor.RED));
        }

        final @Nullable UUID senderId = sender instanceof final PlayerCommander player
            ? player.player().getUUID()
            : null;
        final boolean mine = senderId == null || pin.ownedBy(senderId);
        if (!mine && !sender.hasPermission("bolomap.command.pin.remove.others")
            && !sender.hasPermission("squaremap.command.pin.remove.others")) {
            throw CommandCompleted.withMessage(Messages.PIN_NOT_YOURS.withPlaceholders(
                Components.placeholder("name", pin.name()),
                Components.placeholder("owner", pin.ownerName())).color(NamedTextColor.RED));
        }

        world.removePin(pin.name());
        sender.sendMessage(Messages.PIN_REMOVED.withPlaceholders(
            Components.placeholder("name", pin.name()),
            Components.worldPlaceholder(world)));
    }

    private void executeList(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final List<Pin> pins = world.pins().all();

        if (pins.isEmpty()) {
            sender.sendMessage(Messages.PIN_LIST_EMPTY.withPlaceholders(Components.worldPlaceholder(world)));
            return;
        }
        sender.sendMessage(Messages.PIN_LIST_HEADER.withPlaceholders(
            Components.worldPlaceholder(world),
            Components.placeholder("count", pins.size())));
        for (final Pin pin : pins) {
            sender.sendMessage(Messages.PIN_LIST_ENTRY.withPlaceholders(
                Components.placeholder("name", pin.name()),
                Components.placeholder("icon", pin.icon()),
                Components.placeholder("owner", pin.ownerName()),
                Components.placeholder("x", pin.x()),
                Components.placeholder("y", pin.y()),
                Components.placeholder("z", pin.z())));
        }
    }

    private void executeIcons(final CommandContext<Commander> context) {
        final List<String> names = PinIcons.names();
        if (names.isEmpty()) {
            context.sender().sendMessage(Messages.PIN_ICONS_EMPTY.withPlaceholders());
            return;
        }
        context.sender().sendMessage(Messages.PIN_ICONS_LIST.withPlaceholders(
            Components.placeholder("count", names.size()),
            Components.placeholder("icons", String.join(", ", names))));
    }

    private static ServerPlayer requirePlayer(final Commander sender) {
        if (sender instanceof final PlayerCommander player) {
            return player.player();
        }
        throw CommandCompleted.withMessage(Messages.PIN_PLAYER_ONLY.withPlaceholders().color(NamedTextColor.RED));
    }

    /**
     * A pin's name is how it is referred to in a command and how it is labelled on the map,
     * so it must not be blank or absurdly long.
     *
     * <p>Punctuation is allowed, apostrophes included: chat placeholders are unparsed, so
     * nothing in a name can be read as formatting, and {@link PinLayer} escapes the name
     * before it reaches the web page. Only control characters are refused.</p>
     *
     * @param name the name as typed
     */
    private static void checkName(final String name) {
        boolean bad = name.isBlank() || name.length() > MAX_NAME_LENGTH;
        for (int i = 0; !bad && i < name.length(); i++) {
            bad = name.charAt(i) < ' ' || name.charAt(i) == '\u007f';
        }
        if (bad) {
            throw CommandCompleted.withMessage(Messages.PIN_BAD_NAME.withPlaceholders(
                Components.placeholder("max", MAX_NAME_LENGTH)).color(NamedTextColor.RED));
        }
    }
}
