package com.isnsest.denizenutilities.extensions.objects;

import com.denizenscript.denizen.utilities.flags.PlayerFlagHandler;
import com.denizenscript.denizencore.flags.AbstractFlagTracker;
import com.denizenscript.denizencore.flags.FlaggableObject;
import com.denizenscript.denizencore.objects.Adjustable;
import com.denizenscript.denizencore.objects.Fetchable;
import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.ScriptTag;
import com.denizenscript.denizencore.tags.Attribute;
import com.denizenscript.denizencore.tags.ObjectTagProcessor;
import com.denizenscript.denizencore.tags.TagContext;
import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import com.google.common.net.HostAndPort;
import com.isnsest.denizenutilities.Compatibility;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptContainer;
import com.isnsest.denizenutilities.extensions.events.PlayerConnectionConfigureEvent;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.connection.configuration.PlayerConnectionReconfigureEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.plugin.RegisteredListener;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

// <--[ObjectType]
// @name ConnectionTag
// @prefix connection
// @base ElementTag
// @implements FlaggableObject
// @ExampleTagBase player.connection
// @format
// The identity format for a ConnectionTag is the UUID of the player.
//
// @plugin denizen-utilities, Paper
// @description
// A ConnectionTag represents a player's connection, both during the configuration phase and in game.
//
// This object type is flaggable.
// Its flags are the player's own flags, shared with PlayerTag.
//
// -->
@SuppressWarnings("UnstableApiUsage")
public class ConnectionTag implements FlaggableObject, Adjustable {

    private final PlayerCommonConnection connection;
    private UUID uuid;

    public static Map<UUID, PlayerCommonConnection> activeConnections = new ConcurrentHashMap<>();

    public ConnectionTag(PlayerCommonConnection connection) {
        this.connection = connection;

        if (connection instanceof PlayerGameConnection gameConn) {
            this.uuid = gameConn.getPlayer().getUniqueId();
        } else if (connection instanceof PlayerConfigurationConnection configConn) {
            this.uuid = configConn.getProfile().getId();
        }
    }

    @Fetchable("connection")
    public static ConnectionTag valueOf(String string, TagContext context) {
        if (string == null || string.isEmpty()) {
            return null;
        }

        if (string.startsWith("connection@")) {
            string = string.substring("connection@".length());
        }

        try {
            UUID uuid = UUID.fromString(string);
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                return new ConnectionTag(player.getConnection());
            }
            var conn = activeConnections.get(uuid);
            if (conn != null) {
                return new ConnectionTag(conn);
            }
        }
        catch (IllegalArgumentException ignored) {
        }

        return null;
    }

    public static boolean matches(String input) {
        return input != null && input.startsWith("connection@");
    }

    public UUID getUUID() {
        return uuid;
    }

    @Override
    public AbstractFlagTracker getFlagTracker() {
        return PlayerFlagHandler.getTrackerFor(uuid);
    }

    @Override
    public void reapplyTracker(AbstractFlagTracker tracker) {
    }

    @Override
    public String identify() {
        return "connection@" + uuid;
    }

    @Override
    public String identifySimple() {
        return identify();
    }

    @Override
    public String toString() {
        return identify();
    }

    private String prefix = "Connection";

    @Override
    public String getPrefix() {
        return prefix;
    }

    @Override
    public boolean isUnique() {
        return true;
    }

    @Override
    public ObjectTag setPrefix(String prefix) {
        this.prefix = prefix;
        return this;
    }

    public static ObjectTagProcessor<ConnectionTag> tagProcessor = new ObjectTagProcessor<>();

    public static void register() {
        AbstractFlagTracker.registerFlagHandlers(tagProcessor);

        // <--[tag]
        // @attribute <ConnectionTag.is_connected>
        // @returns ElementTag(Boolean)
        // @plugin denizen-utilities
        // @description
        // Returns whether this connection is currently open and active.
        // -->
        tagProcessor.registerTag(ElementTag.class, "is_connected", (_, object) -> new ElementTag(object.connection.isConnected()));

        // <--[tag]
        // @attribute <ConnectionTag.uuid>
        // @returns ElementTag
        // @plugin denizen-utilities
        // @description
        // Returns the UUID of the player profile associated with this connection.
        // -->
        tagProcessor.registerStaticTag(ElementTag.class, "uuid", (_, object) ->
                new ElementTag(object.uuid.toString()));

        // <--[tag]
        // @attribute <ConnectionTag.name>
        // @returns ElementTag
        // @plugin denizen-utilities
        // @description
        // Returns the name of the player profile associated with this connection.
        // -->
        tagProcessor.registerStaticTag(ElementTag.class, "name", (_, object) -> {
            if (object.connection instanceof PlayerConfigurationConnection connection) {
                return new ElementTag(connection.getProfile().getName());
            } else if (object.connection instanceof PlayerGameConnection connection) {
                return new ElementTag(connection.getPlayer().getName());
            }
            return null;
        });

        // <--[mechanism]
        // @object ConnectionTag
        // @name disconnect
        // @plugin denizen-utilities
        // @input ElementTag
        // @description
        // Disconnects the player and shows them the specified reason. Supports text formatting tags, like in <@link command narrate>.
        // -->
        tagProcessor.registerMechanism("disconnect", false, ElementTag.class, (object, _, input) ->
                object.connection.disconnect(Compatibility.get().parse(input.toString())));

        // <--[mechanism]
        // @object ConnectionTag
        // @name connect
        // @plugin denizen-utilities
        // @input None
        // @description
        // Lets in a player that is held in the connection phase by 'determine wait:5m' in <@link event player connection configure>.
        // -->
        tagProcessor.registerMechanism("connect", false, (object, _) -> {
            CompletableFuture<Boolean> response = PlayerConnectionConfigureEvent.awaitingResponse.get(object.uuid);
            if (response != null) {
                response.complete(true);
            }
        });

        // <--[mechanism]
        // @object ConnectionTag
        // @name reconfigure
        // @plugin denizen-utilities
        // @input None
        // @description
        // If the player is in game, sends them back to the configuration phase.
        // If they are already there because of this mechanism, completes it and returns them to the game.
        // Note: Paper refuses to do this while any plugin listens to its legacy PlayerLoginEvent.
        // -->
        tagProcessor.registerMechanism("reconfigure", false, (object, mechanism) -> {
            if (object.connection instanceof PlayerConfigurationConnection connection) {
                connection.completeReconfiguration();
            } else if (object.connection instanceof PlayerGameConnection connection) {
                RegisteredListener[] legacyListeners = PlayerLoginEvent.getHandlerList().getRegisteredListeners();
                if (legacyListeners.length > 0) {
                    String plugins = Arrays.stream(legacyListeners).map(listener -> listener.getPlugin().getName()).distinct().collect(Collectors.joining(", "));
                    mechanism.echoError("Paper does not allow 'reconfigure' while a plugin listens to PlayerLoginEvent. Plugins that do: " + plugins);
                    return;
                }
                connection.reenterConfiguration();
            }
        });

        // <--[mechanism]
        // @object ConnectionTag
        // @name close_dialog
        // @plugin denizen-utilities
        // @input None
        // @description
        // Closes any currently open dialog for this connection.
        // -->
        tagProcessor.registerMechanism("close_dialog", false, (object, _) -> {
            if (object.connection instanceof PlayerConfigurationConnection connection) {
                connection.getAudience().closeDialog();
            } else if (object.connection instanceof PlayerGameConnection connection) {
                connection.getPlayer().closeDialog();
            }
        });

        // <--[mechanism]
        // @object ConnectionTag
        // @name show_dialog
        // @plugin denizen-utilities
        // @input ScriptTag
        // @description
        // Shows a dialog script to the player, in game or during the connection phase.
        // See <@link language Dialog Script Containers>.
        // -->
        tagProcessor.registerMechanism("show_dialog", false, ScriptTag.class, (object, mechanism, input) -> {
            if (input.getContainer() instanceof DialogScriptContainer container) {
                container.showTo(object.connection, mechanism.context);
                return;
            }
            mechanism.echoError("Invalid script '" + input.getName()
                    + "' for mechanism 'show_dialog': must be a dialog script container.");
        });

        // <--[mechanism]
        // @object ConnectionTag
        // @name transfer
        // @plugin denizen-utilities
        // @input ElementTag
        // @description
        // Sends the player to another Minecraft server, given as 'host' or 'host:port'. The default port is 25565.
        // The other server must have 'accepts-transfers' enabled in its server.properties.
        // @example
        // # Send the player to another server.
        // - adjust <player.connection> transfer:play.example.com:25570
        // -->
        tagProcessor.registerMechanism("transfer", false, ElementTag.class, (object, _, input) -> {
            HostAndPort target = HostAndPort
                    .fromString(input.asString().trim())
                    .withDefaultPort(25565);
            object.connection.transfer(target.getHost(), target.getPort());
        });
    }

    @Override
    public ObjectTag getObjectAttribute(Attribute attribute) {
        return tagProcessor.getObjectAttribute(this, attribute);
    }

    @Override
    public void applyProperty(Mechanism mechanism) {
        mechanism.echoError("Cannot apply properties to a connection!");
    }

    @Override
    public void adjust(Mechanism mechanism) {
        tagProcessor.processMechanism(this, mechanism);
    }

    public static class ConnectionEvents implements Listener {

        @EventHandler
        public void onReconfigure(PlayerConnectionReconfigureEvent event) {
            UUID uuid = event.getConnection().getProfile().getId();
            if (uuid != null) {
                activeConnections.put(uuid, event.getConnection());
            }
        }

        @EventHandler
        public void onConnectionClose(PlayerConnectionCloseEvent event) {
            activeConnections.computeIfPresent(event.getPlayerUniqueId(), (_, connection) -> connection.isConnected() ? connection : null);
        }
    }

}