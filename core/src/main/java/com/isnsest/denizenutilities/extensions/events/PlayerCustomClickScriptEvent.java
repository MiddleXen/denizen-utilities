package com.isnsest.denizenutilities.extensions.events;

import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.JavaReflectedObjectTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import com.denizenscript.denizencore.scripts.queues.core.InstantQueue;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptContainer;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptHelper;
import com.isnsest.denizenutilities.extensions.objects.ConnectionTag;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import net.kyori.adventure.key.Key;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import com.denizenscript.denizencore.utilities.YamlConfiguration;

import java.util.List;


@SuppressWarnings("UnstableApiUsage")
public class PlayerCustomClickScriptEvent extends ScriptEvent implements Listener {

    // <--[event]
    // @Events
    // player custom click
    //
    // @Switch button_id:<id> to only run the event if the ID of the clicked button matches the given matcher.
    // @Switch namespace:<namespace> to only run the event if the namespace of the click matches the given matcher. For buttons of dialog scripts it is 'denizen'.
    // @Switch id:<id> to only run the event if the full ID of the click matches the given matcher, like 'shop:buy' or 'shop:*'. Only on DenizenM, and only for players in game.
    //
    // @Group denizen-utilities
    //
    // @Triggers when a player clicks a button of a dialog, or a text with a CUSTOM click action.
    // For a button of a dialog script, this event runs before the 'script' of the button. See <@link language Dialog Buttons>.
    // Only buttons of the SCRIPT type fire this event.
    // Clicks during the connection phase fire it too. There is no linked player then, use <context.connection> instead.
    //
    // @Plugin denizen-utilities, Paper
    //
    // @Context
    // <context.connection> returns the ConnectionTag of the player that clicked.
    // <context.button_id> returns the ID of the clicked button.
    // <context.namespace> returns the namespace of the click.
    // <context.inputs> returns a MapTag of the dialog inputs and their values. Only for dialog scripts.
    // <context.(input_key)> returns the value of the input with that key.
    // <context.id> returns the full ID of the click, like 'shop:buy'. Only on DenizenM, and only for players in game.
    // <context.payload> returns the text payload of the click, if it has one. Only on DenizenM, and only for players in game.
    // <context.reflect_event> returns a JavaReflectedObjectTag of Paper's PlayerCustomClickEvent.
    //
    // @Player When the player is in game.
    //
    // @Warning A modified client can send any click with any values, so check them before acting on them, the same as you would for a command.
    //
    // @Example
    // # Greet the player with the name they typed into the dialog.
    // on player custom click button_id:submit:
    // - narrate "Hello, <context.applicant_name>!"
    // -->

    public static PlayerCustomClickScriptEvent instance;

    public PlayerCustomClickEvent event;
    public DialogScriptHelper.DialogData dialogData;
    public String buttonId;

    private ScriptEvent builtIn;

    private record ButtonPathInfo(String scriptName, String buttonPath, String buttonId) {}

    public PlayerCustomClickScriptEvent() {
        instance = this;
        registerCouldMatcher("player custom click");
        registerSwitches("button_id", "namespace");
        BuiltInCustomClick.takeOver();
        if (BuiltInCustomClick.isTakenOver()) {
            registerSwitches("id");
        }
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "button_id", buttonId)) {
            return false;
        }
        if (event == null || !runGenericSwitchCheck(path, "namespace", event.getIdentifier().namespace())) {
            return false;
        }
        if (path.switches.containsKey("id") && (builtIn == null || !builtIn.matches(path))) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "connection" -> new ConnectionTag(event.getCommonConnection());
            case "inputs" -> getInputs(dialogData, event.getDialogResponseView());
            case "reflect_event" -> new JavaReflectedObjectTag(event);
            case "namespace" -> new ElementTag(event.getIdentifier().namespace());
            case "button_id" -> new ElementTag(buttonId);
            default -> {
                ObjectTag value = isDialogInput(name) ? null : getBuiltInContext(name);
                if (value == null) {
                    value = getResponseValue(dialogData, event.getDialogResponseView(), name);
                }
                yield value != null ? value : super.getContext(name);
            }
        };
    }

    private boolean isDialogInput(String name) {
        return dialogData != null && dialogData.getInputs() != null && dialogData.getInputs().containsKey(name);
    }

    private ObjectTag getBuiltInContext(String name) {
        return builtIn != null && (name.equals("id") || name.equals("payload")) ? builtIn.getContext(name) : null;
    }

    @Override
    public ScriptEntryData getScriptEntryData() {
        if (event != null && event.getCommonConnection() instanceof PlayerGameConnection gameConnection) {
            return new BukkitScriptEntryData(gameConnection.getPlayer());
        }
        return super.getScriptEntryData();
    }

    public static class DialogEvents implements Listener {
        @EventHandler
        public void onDialogClick(PlayerCustomClickEvent event) {
            if (BuiltInCustomClick.isClickable(event.getIdentifier())) {
                return;
            }

            ButtonPathInfo pathInfo = parseButtonKey(event.getIdentifier());

            var dialogData = DialogScriptHelper.get(event.getCommonConnection(), pathInfo.scriptName());

            PlayerCustomClickScriptEvent click = (PlayerCustomClickScriptEvent) instance.clone();
            click.event = event;
            click.dialogData = dialogData;
            click.buttonId = pathInfo.buttonId();
            click.builtIn = BuiltInCustomClick.of(event);
            click.fire();

            if (pathInfo.scriptName() == null) {
                return;
            }

            DialogScriptContainer container = DialogScriptContainer.byName(pathInfo.scriptName());
            if (container == null) {
                return;
            }
            YamlConfiguration buttonSection = getButtonSection(container, dialogData, pathInfo.buttonPath());
            if (buttonSection == null) {
                return;
            }

            BukkitScriptEntryData entryData;
            if (event.getCommonConnection() instanceof PlayerGameConnection gameConnection) {
                entryData = new BukkitScriptEntryData(gameConnection.getPlayer());
            } else {
                entryData = new BukkitScriptEntryData(null, null);
            }

            List<ScriptEntry> entries = container.getEntries(buttonSection, entryData, "script");
            if (entries != null && !entries.isEmpty()) {
                InstantQueue queue = new InstantQueue(click.getName());
                queue.addEntries(entries);
                queue.setContextSource(click);
                queue.start(true);
            }
        }
    }

    private static ObjectTag getResponseValue(DialogScriptHelper.DialogData dialogData, DialogResponseView responseView, String name) {
        if (responseView == null) return null;

        if (dialogData != null && dialogData.getInputs() != null) {
            DialogScriptHelper.InputType type = dialogData.getInputs().get(name);
            if (type != null) {
                return switch (type) {
                    case TEXT, SINGLE -> {
                        String text = responseView.getText(name);
                        yield text != null ? new ElementTag(text) : null;
                    }
                    case BOOLEAN -> new ElementTag(Boolean.TRUE.equals(responseView.getBoolean(name)));
                    case NUMBER -> {
                        Float v = responseView.getFloat(name);
                        yield v != null ? new ElementTag(v) : null;
                    }
                };
            }
        }

        Float f = responseView.getFloat(name);
        if (f != null) return new ElementTag(f);

        Boolean bool = responseView.getBoolean(name);
        if (bool != null) return new ElementTag(bool);

        String string = responseView.getText(name);
        if (string != null) return new ElementTag(string);

        return null;
    }

    private static ButtonPathInfo parseButtonKey(Key key) {
        String value = key.value();

        if (!key.namespace().equals("denizen") || !value.contains("/")) {
            int lastDot = value.lastIndexOf('.');
            String buttonId = lastDot >= 0 ? value.substring(lastDot + 1) : value;
            return new ButtonPathInfo(null, value, buttonId);
        }

        int slashIdx = value.indexOf('/');
        String scriptName = value.substring(0, slashIdx);
        String buttonPath = value.substring(slashIdx + 1);

        int lastDot = buttonPath.lastIndexOf('.');
        String buttonId = lastDot >= 0 ? buttonPath.substring(lastDot + 1) : buttonPath;

        return new ButtonPathInfo(scriptName, buttonPath, buttonId);
    }

    private static YamlConfiguration getButtonSection(DialogScriptContainer container, DialogScriptHelper.DialogData dialogData, String buttonPath) {
        int firstDot = buttonPath.indexOf('.');
        if (firstDot >= 0) {
            String sectionName = buttonPath.substring(0, firstDot);
            String subPath = buttonPath.substring(firstDot + 1);
            YamlConfiguration parentSection = dialogData != null ? dialogData.getConfigurationMap().get(sectionName) : null;
            if (parentSection == null) {
                parentSection = DialogScriptContainer.findSection(container.getContents(), sectionName);
            }
            return DialogScriptContainer.findSection(parentSection, subPath);
        }
        if (dialogData != null) {
            YamlConfiguration section = dialogData.getConfigurationMap().get(buttonPath);
            if (section != null) {
                return section;
            }
        }
        return DialogScriptContainer.findSection(container.getContents(), buttonPath);
    }

    private static MapTag getInputs(DialogScriptHelper.DialogData dialogData, DialogResponseView responseView) {
        MapTag inputs = new MapTag();
        if (dialogData == null || dialogData.getInputs() == null || responseView == null) {
            return inputs;
        }
        for (String key : dialogData.getInputs().keySet()) {
            ObjectTag val = getResponseValue(dialogData, responseView, key);
            if (val != null) {
                inputs.putObject(key, val);
            }
        }
        return inputs;
    }
}