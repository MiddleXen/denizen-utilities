package com.isnsest.denizenutilities.extensions.properties;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.tags.BukkitTagContext;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptContainer;
import com.isnsest.denizenutilities.extensions.objects.ConnectionTag;
import com.isnsest.denizenutilities.util.DenizenM;

public class PlayerExtensions {

    public static void register() {

        // <--[tag]
        // @attribute <PlayerTag.connection>
        // @returns ConnectionTag
        // @plugin denizen-utilities
        // @description
        // Returns the ConnectionTag of this online player.
        // @example
        // # Send the player to another server.
        // - adjust <player.connection> transfer:play.example.com:25565
        // -->
        PlayerTag.registerOnlineOnlyTag(ConnectionTag.class, "connection", (_, object) ->
                new ConnectionTag(object.getPlayerEntity().getConnection()));
        DenizenM.markTagsAsyncSafe(PlayerTag.tagProcessor, "player", "connection");

        // <--[mechanism]
        // @object PlayerTag
        // @name show_dialog
        // @input ElementTag
        // @plugin denizen-utilities, Paper
        // @description
        // Opens a dialog script for the player. To give definitions to the dialog, use <@link command showdialog>.
        // See <@link language Dialog Script Containers>.
        // -->
        PlayerTag.registerOnlineOnlyMechanism("show_dialog", ElementTag.class, (object, mechanism, input) -> {
            BukkitTagContext context = new BukkitTagContext((BukkitTagContext) mechanism.context);
            context.player = new PlayerTag(object.getPlayerEntity());
            DialogScriptContainer container = DialogScriptContainer.byName(input.asString());
            if (container == null) {
                mechanism.echoError("Invalid dialog script: '" + input.asString() + "' (missing, or not a 'dialog' script)");
                return;
            }
            container.showTo(object.getPlayerEntity().getConnection(), context);
        });

        // <--[mechanism]
        // @object PlayerTag
        // @name close_dialog
        // @input None
        // @plugin denizen-utilities, Paper
        // @description
        // Closes the dialog the player has open.
        // -->
        PlayerTag.registerOnlineOnlyMechanism("close_dialog", (object, _) -> {
            object.getPlayerEntity().closeDialog();
        });
    }
}
