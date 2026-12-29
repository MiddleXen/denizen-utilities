package com.isnsest.denizenutilities.extensions.events;

import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.DurationTag;
import com.denizenscript.denizencore.objects.core.JavaReflectedObjectTag;
import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.extensions.objects.ConnectionTag;
import com.isnsest.denizenutilities.util.MainThread;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@SuppressWarnings("UnstableApiUsage")
public class PlayerConnectionConfigureEvent extends ScriptEvent implements Listener {

    // <--[event]
    // @Events
    // player connection configure
    //
    // @Group denizen-utilities
    //
    // @Triggers when a player's connection is being configured, before the player joins the world.
    // There is no linked player yet, use <context.connection> instead.
    //
    // @Context
    // <context.connection> returns the ConnectionTag.
    // <context.reflect_event> returns a JavaReflectedObjectTag of Paper's AsyncPlayerConnectionConfigureEvent.
    //
    // @Determine
    // "WAIT:" + DurationTag to keep the player in the connection phase, for example to show a dialog.
    // Use <@link mechanism ConnectionTag.connect> to let the player in. If that does not happen in the given time, the player is disconnected.
    //
    // @Plugin denizen-utilities, Paper
    //
    // @Example
    // # Let the player in only after they accept the rules. The button of the dialog flags the connection and adjusts 'connect' on it.
    // on player connection configure:
    // - if !<context.connection.has_flag[rules_accepted]>:
    //     - adjust <context.connection> show_dialog:rules_dialog
    //     - determine wait:5m
    // -->

    public static final Map<UUID, CompletableFuture<Boolean>> awaitingResponse = new ConcurrentHashMap<>();

    public AsyncPlayerConnectionConfigureEvent event;
    public Long timeout;

    public PlayerConnectionConfigureEvent() {
        registerCouldMatcher("player connection configure");
        this.<PlayerConnectionConfigureEvent, DurationTag>registerDetermination("WAIT", DurationTag.class, (evt, _, output) ->
                evt.timeout = output.getMillis());
    }

    @Override
    public void init() {
        Bukkit.getPluginManager().registerEvents(this, DenizenUtilities.getInstance());
    }

    @Override
    public void destroy() {
        HandlerList.unregisterAll(this);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "connection" -> new ConnectionTag(event.getConnection());
            case "reflect_event" -> new JavaReflectedObjectTag(event);
            default -> super.getContext(name);
        };
    }

    @EventHandler
    public void onPlayerConfigure(AsyncPlayerConnectionConfigureEvent event) {
        PlayerConfigurationConnection connection = event.getConnection();
        UUID uniqueId = connection.getProfile().getId();
        if (uniqueId == null) return;

        ConnectionTag.activeConnections.put(uniqueId, event.getConnection());

        PlayerConnectionConfigureEvent altEvent = (PlayerConnectionConfigureEvent) this.clone();

        altEvent.event = event;

        CompletableFuture<Boolean> response = new CompletableFuture<>();
        CompletableFuture<Boolean> previous = awaitingResponse.put(uniqueId, response);
        if (previous != null) {
            previous.complete(false);
        }

        try {
            PlayerConnectionConfigureEvent result = (PlayerConnectionConfigureEvent) MainThread.fireAndWait(altEvent);
            if (result == null || result.timeout == null || !connection.isConnected()) return;

            response.completeOnTimeout(false, result.timeout, TimeUnit.MILLISECONDS);

            Audience audience = connection.getAudience();

            if (!response.join()) {
                audience.closeDialog();
                connection.disconnect(Component.empty());
            }
        } finally {
            awaitingResponse.remove(uniqueId, response);
        }
    }

    @EventHandler
    void onConnectionClose(PlayerConnectionCloseEvent event) {
        var uuid = event.getPlayerUniqueId();
        PlayerCommonConnection active = ConnectionTag.activeConnections.get(uuid);
        if (active != null && active.isConnected()) return;

        CompletableFuture<Boolean> response = awaitingResponse.remove(uuid);
        if (response != null) {
            response.complete(false);
        }
    }
}
