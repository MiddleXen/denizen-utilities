package com.isnsest.denizenutilities.extensions.events;

import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import net.kyori.adventure.key.Key;

import java.lang.reflect.Field;

@SuppressWarnings("UnstableApiUsage")
final class BuiltInCustomClick {

    private static final String CLASS_NAME = "com.denizenscript.denizen.paper.events.PlayerCustomClickScriptEvent";
    private static final Key CLICKABLE = Key.key("denizen", "clickable");

    private static ScriptEvent original;
    private static Field eventField, playerField, idField;

    private BuiltInCustomClick() {
    }

    static void takeOver() {
        for (ScriptEvent event : ScriptEvent.events) {
            if (event.getClass().getName().equals(CLASS_NAME)) {
                takeOver(event);
                return;
            }
        }
    }

    private static void takeOver(ScriptEvent event) {
        try {
            eventField = event.getClass().getField("event");
            playerField = event.getClass().getField("player");
            idField = event.getClass().getField("id");
        } catch (NoSuchFieldException e) {
            return;
        }
        ScriptEvent.events.remove(event);
        ScriptEvent.legacyCouldMatchEvents.remove(event);
        ScriptEvent.couldMatchOptimizer.values().forEach(events -> events.remove(event));
        original = event;
    }

    static boolean isTakenOver() {
        return original != null;
    }

    static boolean isClickable(Key key) {
        return original != null && key.equals(CLICKABLE);
    }

    static ScriptEvent of(PlayerCustomClickEvent click) {
        if (original == null || !(click.getCommonConnection() instanceof PlayerGameConnection connection)) {
            return null;
        }
        ScriptEvent copy = original.clone();
        try {
            eventField.set(copy, click);
            playerField.set(copy, connection.getPlayer());
            idField.set(copy, click.getIdentifier().asString());
        } catch (IllegalAccessException e) {
            Debug.echoError(e);
            return null;
        }
        return copy;
    }
}
