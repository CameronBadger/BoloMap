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
import org.incendo.cloud.parser.standard.IntegerParser;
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

import static org.incendo.cloud.minecraft.extras.RichDescription.richDescription;
import static xyz.jpenilla.squaremap.common.command.argument.parser.MapWorldParser.mapWorldParser;

/**
 * Bolomap: the pin commands - the places players put on the map themselves.
 *
 * <p>A pin's name is the last argument of every command and is read greedily, so it may contain
 * spaces without quoting. Anything else therefore comes before it, which is why naming a world
 * explicitly is spelt {@code in &lt;world&gt;} rather than as a trailing argument. Renaming is
 * the one command that needs two names, so there the existing pin is a single quoted word.</p>
 *
 * <p>A pin belongs to the player who placed it. Touching someone else's needs a separate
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
        // add
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("add")
                .required("icon", StringParser.stringParser(),
                    richDescription(Messages.PIN_ICON_ARGUMENT_DESCRIPTION), iconSuggestions())
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_ADD_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.add"))
                .handler(this::executeAdd));

        // add at given coordinates, in a named world: works from the console too
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("addat")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("x", IntegerParser.integerParser())
                .required("y", IntegerParser.integerParser())
                .required("z", IntegerParser.integerParser())
                .required("icon", StringParser.stringParser(),
                    richDescription(Messages.PIN_ICON_ARGUMENT_DESCRIPTION), iconSuggestions())
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_ADDAT_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.add"))
                .handler(this::executeAddAt));

        // remove
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("remove")
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_REMOVE_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.remove"))
                .handler(this::executeRemove));
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("remove").literal("in")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_REMOVE_IN_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.remove"))
                .handler(this::executeRemove));

        // move to where the player stands
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("move")
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_MOVE_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeMove));

        // change the icon
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("icon")
                .required("icon", StringParser.stringParser(),
                    richDescription(Messages.PIN_ICON_ARGUMENT_DESCRIPTION), iconSuggestions())
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_ICON_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeIcon));
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("icon").literal("in")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("icon", StringParser.stringParser(),
                    richDescription(Messages.PIN_ICON_ARGUMENT_DESCRIPTION), iconSuggestions())
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_ICON_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeIcon));

        // show or hide the name on the map
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("label")
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_LABEL_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeLabel));
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("label").literal("in")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_LABEL_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeLabel));

        // rename: the only command needing two names, so the existing one is a single word
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("rename")
                .required("pin", StringParser.quotedStringParser(),
                    richDescription(Messages.PIN_EXISTING_ARGUMENT_DESCRIPTION))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NEW_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_RENAME_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeRename));
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("rename").literal("in")
                .required("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .required("pin", StringParser.quotedStringParser(),
                    richDescription(Messages.PIN_EXISTING_ARGUMENT_DESCRIPTION))
                .required("name", StringParser.greedyStringParser(),
                    richDescription(Messages.PIN_NEW_NAME_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_RENAME_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.edit"))
                .handler(this::executeRename));

        // list and icons
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("list")
                .optional("world", mapWorldParser(), richDescription(Messages.OPTIONAL_WORLD_ARGUMENT_DESCRIPTION))
                .commandDescription(richDescription(Messages.PIN_LIST_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.list"))
                .handler(this::executeList));
        this.commands.registerSubcommand(builder ->
            builder.literal("pin").literal("icons")
                .commandDescription(richDescription(Messages.PIN_ICONS_COMMAND_DESCRIPTION))
                .permission(permission("command.pin.list"))
                .handler(this::executeIcons));
    }

    private static SuggestionProvider<Commander> iconSuggestions() {
        return SuggestionProvider.blockingStrings((context, input) -> PinIcons.names());
    }

    private void executeAdd(final CommandContext<Commander> context) {
        final ServerPlayer player = requirePlayer(context.sender());
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        if (!world.serverLevel().equals(player.level())) {
            throw CommandCompleted.withMessage(Messages.PIN_MUST_BE_IN_WORLD.withPlaceholders(
                Components.worldPlaceholder(world)).color(NamedTextColor.RED));
        }
        final BlockPos pos = player.blockPosition();
        this.place(context, world, pos.getX(), pos.getY(), pos.getZ(),
            player.getUUID(), player.getGameProfile().name());
    }

    private void executeAddAt(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = context.get("world");
        final @Nullable ServerPlayer player = sender instanceof final PlayerCommander p ? p.player() : null;
        this.place(context, world,
            context.get("x"), context.get("y"), context.get("z"),
            player == null ? null : player.getUUID(),
            player == null ? Messages.PIN_CONSOLE_OWNER : player.getGameProfile().name());
    }

    private void place(
        final CommandContext<Commander> context,
        final MapWorldInternal world,
        final int x,
        final int y,
        final int z,
        final @Nullable UUID owner,
        final String ownerName
    ) {
        final String icon = requireIcon(context.get("icon"));
        final String name = checkedName(context.get("name"));
        final Pin pin = new Pin(name, icon, x, y, z, owner, ownerName, System.currentTimeMillis(), false);
        if (!world.addPin(pin)) {
            throw CommandCompleted.withMessage(Messages.PIN_NAME_TAKEN.withPlaceholders(
                Components.placeholder("name", name)).color(NamedTextColor.RED));
        }
        context.sender().sendMessage(Messages.PIN_ADDED.withPlaceholders(
            Components.placeholder("name", name),
            Components.placeholder("icon", icon),
            Components.placeholder("x", x),
            Components.placeholder("y", y),
            Components.placeholder("z", z),
            Components.worldPlaceholder(world)));
    }

    private void executeRemove(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final Pin pin = requirePin(world, context.get("name"));
        requireMayTouch(sender, pin, "command.pin.remove.others");

        world.removePin(pin.name());
        sender.sendMessage(Messages.PIN_REMOVED.withPlaceholders(
            Components.placeholder("name", pin.name()),
            Components.worldPlaceholder(world)));
    }

    private void executeMove(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final ServerPlayer player = requirePlayer(sender);
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        if (!world.serverLevel().equals(player.level())) {
            throw CommandCompleted.withMessage(Messages.PIN_MUST_BE_IN_WORLD.withPlaceholders(
                Components.worldPlaceholder(world)).color(NamedTextColor.RED));
        }
        final Pin pin = requirePin(world, context.get("name"));
        requireMayTouch(sender, pin, "command.pin.edit.others");

        final BlockPos pos = player.blockPosition();
        this.update(sender, world, pin, pin.movedTo(pos.getX(), pos.getY(), pos.getZ()));
        sender.sendMessage(Messages.PIN_MOVED.withPlaceholders(
            Components.placeholder("name", pin.name()),
            Components.placeholder("x", pos.getX()),
            Components.placeholder("y", pos.getY()),
            Components.placeholder("z", pos.getZ())));
    }

    private void executeIcon(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final Pin pin = requirePin(world, context.get("name"));
        requireMayTouch(sender, pin, "command.pin.edit.others");

        final String icon = requireIcon(context.get("icon"));
        this.update(sender, world, pin, pin.withIcon(icon));
        sender.sendMessage(Messages.PIN_ICON_CHANGED.withPlaceholders(
            Components.placeholder("name", pin.name()),
            Components.placeholder("icon", icon)));
    }

    private void executeLabel(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final Pin pin = requirePin(world, context.get("name"));
        requireMayTouch(sender, pin, "command.pin.edit.others");

        final boolean show = !pin.label();
        this.update(sender, world, pin, pin.withLabel(show));
        sender.sendMessage((show ? Messages.PIN_LABEL_SHOWN : Messages.PIN_LABEL_HIDDEN)
            .withPlaceholders(Components.placeholder("name", pin.name())));
    }

    private void executeRename(final CommandContext<Commander> context) {
        final Commander sender = context.sender();
        final MapWorldInternal world = CommandWorldResolver.resolveWorld(context);
        final Pin pin = requirePin(world, context.get("pin"));
        requireMayTouch(sender, pin, "command.pin.edit.others");

        final String name = checkedName(context.get("name"));
        this.update(sender, world, pin, pin.renamedTo(name));
        sender.sendMessage(Messages.PIN_RENAMED.withPlaceholders(
            Components.placeholder("old", pin.name()),
            Components.placeholder("name", name)));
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
                Components.placeholder("label", pin.label() ? Messages.PIN_LIST_LABELLED : ""),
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

    private void update(
        final Commander sender,
        final MapWorldInternal world,
        final Pin existing,
        final Pin updated
    ) {
        if (!world.updatePin(existing, updated)) {
            throw CommandCompleted.withMessage(Messages.PIN_NAME_TAKEN.withPlaceholders(
                Components.placeholder("name", updated.name())).color(NamedTextColor.RED));
        }
    }

    private static ServerPlayer requirePlayer(final Commander sender) {
        if (sender instanceof final PlayerCommander player) {
            return player.player();
        }
        throw CommandCompleted.withMessage(Messages.PIN_PLAYER_ONLY.withPlaceholders().color(NamedTextColor.RED));
    }

    private static Pin requirePin(final MapWorldInternal world, final String name) {
        final @Nullable Pin pin = world.pins().get(name.trim());
        if (pin == null) {
            throw CommandCompleted.withMessage(Messages.PIN_NO_SUCH_PIN.withPlaceholders(
                Components.placeholder("name", name.trim()),
                Components.worldPlaceholder(world)).color(NamedTextColor.RED));
        }
        return pin;
    }

    private static String requireIcon(final String input) {
        final String icon = input.toLowerCase(Locale.ROOT);
        if (!PinIcons.has(icon)) {
            throw CommandCompleted.withMessage(Messages.PIN_NO_SUCH_ICON.withPlaceholders(
                Components.placeholder("icon", icon),
                Components.placeholder("icons", String.join(", ", PinIcons.names()))
            ).color(NamedTextColor.RED));
        }
        return icon;
    }

    /**
     * Refuses the command unless the sender owns the pin or holds the node that allows
     * touching other people's. The console owns nothing and may touch anything.
     *
     * @param sender the sender
     * @param pin    the pin
     * @param node   the node below the prefix that allows touching other people's pins
     */
    private static void requireMayTouch(final Commander sender, final Pin pin, final String node) {
        if (!(sender instanceof final PlayerCommander player)) {
            return;
        }
        if (pin.ownedBy(player.player().getUUID())) {
            return;
        }
        if (sender.hasPermission("bolomap." + node) || sender.hasPermission("squaremap." + node)) {
            return;
        }
        throw CommandCompleted.withMessage(Messages.PIN_NOT_YOURS.withPlaceholders(
            Components.placeholder("name", pin.name()),
            Components.placeholder("owner", pin.ownerName())).color(NamedTextColor.RED));
    }

    /**
     * A pin's name is how it is referred to in a command and how it is labelled on the map,
     * so it must not be blank or absurdly long.
     *
     * <p>Punctuation is allowed, apostrophes included: chat placeholders are unparsed, so
     * nothing in a name can be read as formatting, and the pin layer escapes the name before
     * it reaches the web page. Only control characters are refused.</p>
     *
     * @param input the name as typed
     * @return the name, trimmed
     */
    private static String checkedName(final String input) {
        final String name = input.trim();
        boolean bad = name.isBlank() || name.length() > MAX_NAME_LENGTH;
        for (int i = 0; !bad && i < name.length(); i++) {
            bad = name.charAt(i) < ' ' || name.charAt(i) == '\u007f';
        }
        if (bad) {
            throw CommandCompleted.withMessage(Messages.PIN_BAD_NAME.withPlaceholders(
                Components.placeholder("max", MAX_NAME_LENGTH)).color(NamedTextColor.RED));
        }
        return name;
    }
}
