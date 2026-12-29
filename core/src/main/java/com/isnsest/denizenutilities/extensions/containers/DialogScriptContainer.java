package com.isnsest.denizenutilities.extensions.containers;

import com.denizenscript.denizen.objects.ItemTag;
import com.denizenscript.denizen.tags.BukkitTagContext;
import com.denizenscript.denizencore.objects.ArgumentHelper;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.objects.core.ScriptTag;
import com.denizenscript.denizencore.scripts.*;
import com.denizenscript.denizencore.scripts.containers.ScriptContainer;
import com.denizenscript.denizencore.scripts.queues.core.InstantQueue;
import com.denizenscript.denizencore.tags.TagContext;
import com.denizenscript.denizencore.tags.TagManager;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.denizenscript.denizencore.utilities.YamlConfiguration;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.denizenscript.denizencore.utilities.text.StringHolder;
import com.isnsest.denizenutilities.Compatibility;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptHelper.DialogData;
import com.isnsest.denizenutilities.extensions.containers.DialogScriptHelper.InputType;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import io.papermc.paper.registry.data.dialog.input.*;
import io.papermc.paper.registry.data.dialog.type.*;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.regex.Pattern;

import static com.isnsest.denizenutilities.extensions.containers.DialogScriptHelper.mapToConfig;

@SuppressWarnings("UnstableApiUsage")
public class DialogScriptContainer extends ScriptContainer {

    // <--[language]
    // @name Dialog Script Containers
    // @group denizen-utilities
    // @plugin denizen-utilities, Paper
    // @description
    // Dialog script containers define custom dialogs: windows with text, items, input fields and buttons that the client draws itself.
    // They need Minecraft 1.21.7 or newer.
    //
    // Open a dialog with <@link command showdialog>, <@link mechanism PlayerTag.show_dialog>,
    // or <@link mechanism ConnectionTag.show_dialog> while the player is still connecting.
    //
    // Each dialog requires a 'base' section with a title and a type. The type decides which buttons the dialog has:
    // - confirm : two buttons, 'yes' and 'no'. Both are required.
    // - notice  : a single button, 'button'. Without it, the dialog has the default "OK" button.
    // - list    : a button for each dialog script listed in 'dialogs'.
    // - multi   : any number of buttons in a grid, listed in 'buttons'. At least one is required.
    //
    // The contents are described in <@link language Dialog Bodies>, <@link language Dialog Inputs> and <@link language Dialog Buttons>.
    //
    // <code>
    // Dialog_Script_Name:
    //     type: dialog
    //
    //     # Names for the values given with 'showdialog <dialog> def:<value>|...'.
    //     # They can be used in the tags of the dialog, such as the title or the labels,
    //     # but not in the 'script' of a button and not in 'procedural'.
    //     # | Some dialog scripts can have this key!
    //     definitions: quest_id|reward
    //
    //     # | All dialog scripts MUST have this key!
    //     base:
    //         type: multi
    //         title: <yellow>Quest <[quest_id]>
    //
    //         # The name of this dialog on the button that opens it from a 'list' dialog. By default, the title is used.
    //         external title: Quest
    //
    //         # Whether the player can close the dialog with the escape key. The default is true.
    //         can close with escape: true
    //
    //         # What the client does after a click on a button:
    //         # 'CLOSE' closes the dialog and is the default, 'NONE' keeps it open,
    //         # and 'WAIT_FOR_RESPONSE' shows a waiting screen until the server opens or closes a dialog.
    //         after action: CLOSE
    //
    //         # The number of columns the buttons are placed in. The default is 2.
    //         # | Only for 'multi' and 'list'.
    //         columns: 3
    //
    //         # The width of the buttons. The default is 150.
    //         # | Only for 'list'. Other buttons have their own 'width'.
    //         button width: 100
    //
    //         # An additional button below the others.
    //         # | Only for 'multi' and 'list'.
    //         exit button:
    //             label: Exit
    //
    //     # The dialog scripts to show buttons for.
    //     # | Only for 'list'.
    //     dialogs:
    //     - other_dialog_script
    //
    //     # The text and the items at the top of the dialog.
    //     bodies:
    //         my_text:
    //             type: message
    //             message: The reward is <[reward]> coins.
    //
    //     # The input fields.
    //     inputs:
    //         nickname:
    //             type: text
    //             label: Your nickname
    //
    //     # The buttons. 'multi' uses 'buttons', 'confirm' uses 'yes' and 'no', 'notice' uses 'button'.
    //     buttons:
    //         submit:
    //             label: Submit
    //             script:
    //             - narrate "Your nickname is <context.nickname>."
    // </code>
    //
    // CONDITIONS:
    // Any body, input and button can have a 'condition' key with a tag. It is shown only when the tag returns true.
    // For example: 'condition: <player.has_flag[vip]>'.
    //
    // GENERATED CONTENTS:
    // A 'procedural' section is a script that runs every time the dialog is opened, and determines a map for 'buttons', 'inputs' or 'bodies'.
    // The map has the same format as the section with that name, and replaces this section completely.
    // The script must not wait. To determine several maps, use 'determine passively'.
    // Tags inside a 'script' key are not read until the button is clicked. The definitions do not exist anymore then,
    // so use <context.button_id> to find out which button it was.
    //
    // <code>
    // Dialog_With_Generated_Buttons:
    //     type: dialog
    //     base:
    //         type: multi
    //         title: Pick a number
    //         columns: 5
    //     procedural:
    //     - repeat 15 as:x:
    //         - definemap button:
    //             label: <[x]>
    //             width: 40
    //             script:
    //             - narrate "You picked <context.button_id>."
    //         - define buttons.<[x]>:<[button]>
    //     - determine buttons:<[buttons]>
    // </code>
    // -->

    // <--[language]
    // @name Dialog Inputs
    // @group denizen-utilities
    // @plugin denizen-utilities, Paper
    // @description
    // Inputs are the fields a player can fill in. They are listed in the 'inputs' key of <@link language Dialog Script Containers>.
    //
    // The values are available in the 'script' of the button that was clicked, and in <@link event player custom click>:
    // <context.[key]> returns the value of one input, for example <context.applicant_name>.
    // <context.inputs> returns a MapTag of all of them.
    //
    // Keys for all types:
    // - type: text, boolean, number or single (Required)
    // - label: <text> (Required)
    // - key: the name of the value in the context, made of letters, digits and '_'. By default, it is the name of the input in the script.
    // - condition: <tag>, to show the input only when the tag returns true.
    //
    // TEXT
    // A field to type text in.
    //
    // - initial: the text that is already in the field. It must not be longer than 'max length'.
    // - max length: <number>, the default is 32.
    // - width: <number>, the default is 200.
    // - label visible: true/false, the default is true.
    // - multiline options: makes a field with several lines.
    //     max lines: <number>
    //     height: <number>
    //
    // BOOLEAN
    // A checkbox. The value is true or false.
    //
    // - initial: true/false, the default is false.
    // - on true: <text>
    // - on false: <text>
    // The last two only matter for command templates of the client, which dialog scripts do not use. They change nothing on the screen or in the context.
    //
    // NUMBER
    // A slider.
    //
    // - start: <decimal> (Required)
    // - end: <decimal> (Required)
    // - initial: <decimal>, the default is the middle of the slider.
    // - step: <decimal>, the distance between two values. Without it, any value can be chosen.
    // - width: <number>, the default is 200.
    // - label format: how the label and the value are shown, for example "%s: %s", where the first is the label and the second is the value.
    //
    // SINGLE
    // A button that switches between several options. The value is the ID of the chosen option.
    //
    // - label visible: true/false, the default is true.
    // - width: <number>, the default is 200.
    // - options: (Required)
    //     option_name:
    //         id: the value of the option. By default, it is the name of the option in the script.
    //         display: <text>, the default is the ID.
    //         initial: true/false, whether this option is chosen from the start. Only one option can have it.
    //
    // <code>
    // inputs:
    //     applicant_name:
    //         type: text
    //         label: Your name
    //         max length: 20
    //     age:
    //         type: number
    //         label: Your age
    //         start: 10
    //         end: 99
    //         step: 1
    //     color:
    //         type: single
    //         label: Team
    //         options:
    //             red:
    //                 display: <red>Red
    //             blue:
    //                 display: <blue>Blue
    // </code>
    // -->

    // <--[language]
    // @name Dialog Buttons
    // @group denizen-utilities
    // @plugin denizen-utilities, Paper
    // @description
    // Where the buttons of a dialog are listed depends on its type, see <@link language Dialog Script Containers>.
    //
    // Keys for all buttons:
    // - label: <text> (Required)
    // - tooltip: <text>, shown when the player points at the button.
    // - width: <number>, the default is 150.
    // - condition: <tag>, to show the button only when the tag returns true.
    // - type: SCRIPT (the default), RUN_COMMAND, OPEN_URL or COPY_TO_CLIPBOARD
    //
    // SCRIPT
    // Runs the commands in the 'script' key. A button without this key only closes the dialog.
    //
    // <context.connection> returns the ConnectionTag of the player.
    // <context.button_id> returns the ID of the button: its name in lowercase, with '_' in place of spaces and other special characters.
    // For the exit button, the ID is 'exit_button'.
    // <context.inputs> returns a MapTag of all inputs and their values.
    // <context.[key]> returns the value of one input, see <@link language Dialog Inputs>.
    // <context.namespace> returns 'denizen'.
    //
    // The player is linked to the script, except during the connection phase, where only <context.connection> is available.
    // Every such click also fires <@link event player custom click>.
    //
    // RUN_COMMAND
    // Makes the player run the command in the 'command' key.
    //
    // OPEN_URL
    // Asks the player to open the address in the 'url' key.
    //
    // COPY_TO_CLIPBOARD
    // Copies the text in the 'text' key.
    //
    // <code>
    // buttons:
    //     hello:
    //         label: <green>Say hello
    //         tooltip: Click me
    //         script:
    //         - narrate "Hello, <player.name>!"
    //     spawn:
    //         label: Go to spawn
    //         type: RUN_COMMAND
    //         command: /spawn
    //     site:
    //         label: Our site
    //         type: OPEN_URL
    //         url: https://example.com
    //     ip:
    //         label: Copy the address
    //         type: COPY_TO_CLIPBOARD
    //         text: play.example.com
    // </code>
    // -->

    // <--[language]
    // @name Dialog Bodies
    // @group denizen-utilities
    // @plugin denizen-utilities, Paper
    // @description
    // Bodies are the text and the items at the top of a dialog. They are listed in the 'bodies' key of <@link language Dialog Script Containers>,
    // and shown in the same order.
    //
    // Keys for all types:
    // - type: message or item (Required)
    // - condition: <tag>, to show the body only when the tag returns true.
    //
    // MESSAGE
    // Shows text.
    //
    // - message: <text> (Required). Can be a list, then each entry is a separate line.
    // - width: <number>, the default is 200.
    //
    // ITEM
    // Shows an item.
    //
    // - item: <ItemTag> (Required)
    // - width: <number>, the default is 16.
    // - height: <number>, the default is 16.
    // - show tooltip: true/false, whether the item has a tooltip. The default is true.
    // - show decorations: true/false, whether the amount and the durability are shown. The default is true.
    // - description: the text next to the item.
    //     message: <text>
    //     width: <number>
    //
    // <code>
    // bodies:
    //     rules:
    //         type: message
    //         message:
    //         - <gold>1. <gray>No griefing.
    //         - <gold>2. <gray>Be kind in chat.
    //     reward:
    //         type: item
    //         item: diamond[quantity=3]
    //         description:
    //             message: Your reward
    // </code>
    // -->

    private static final Pattern INVALID_KEY_CHARS = Pattern.compile("[^a-z0-9_./-]");

    @SuppressWarnings("unchecked")
    public DialogScriptContainer(YamlConfiguration configurationSection, String scriptContainerName) {
        if (configurationSection.contains("procedural")) {
            List<Object> procedural = (List<Object>) DialogScriptHelper.deeplyEscapeTags(
                    configurationSection.getList("procedural"),
                    "<context.connection",
                    "<context.inputs"
            );

            configurationSection.set("procedural", procedural);
        }
        super(configurationSection, scriptContainerName);
    }

    private InputType parseInput(String type) {
        return switch (CoreUtilities.toLowerCase(type)) {
            case "text" -> InputType.TEXT;
            case "single" -> InputType.SINGLE;
            case "boolean", "bool" -> InputType.BOOLEAN;
            case "number" -> InputType.NUMBER;
            default -> {
                Debug.echoError("Dialog script '" + getName() + "' has unknown input type: " + type);
                yield null;
            }
        };
    }

    public Dialog getDialogFrom(TagContext context, PlayerCommonConnection connection) {
        if (context == null) {
            context = new BukkitTagContext(null, null, new ScriptTag(this));
        }

        final Map<String, YamlConfiguration> proceduralData = new HashMap<>();
        final DialogData dialogData = new DialogData();
        dialogData.connection = connection;

        proceduralData.put("inputs", getConfigurationSection("inputs"));
        proceduralData.put("bodies", getConfigurationSection("bodies"));
        proceduralData.put("buttons", getConfigurationSection("buttons"));

        if (containsScriptSection("procedural")) {
            TagContext finalContext = context;
            InstantQueue queue = new InstantQueue(getName());
            List<ScriptEntry> entries = getEntries(context.getScriptEntryData(), "procedural");
            queue.addEntries(entries);
            queue.determinationTarget = (s, object) -> {
                if (!object.canBeType(MapTag.class)) {
                    return;
                }
                if (s.equalsIgnoreCase("inputs"))
                    proceduralData.put("inputs", mapToConfig(object.asType(MapTag.class, finalContext)));
                if (s.equalsIgnoreCase("bodies"))
                    proceduralData.put("bodies", mapToConfig(object.asType(MapTag.class, finalContext)));
                if (s.equalsIgnoreCase("buttons"))
                    proceduralData.put("buttons", mapToConfig(object.asType(MapTag.class, finalContext)));
            };
            queue.start();
        }

        dialogData.configurationMap = proceduralData;

        DialogBase dialogBase = getDialogBase(context, dialogData);
        if (dialogBase == null) {
            return null;
        }

        DialogType dialogType = getDialogType(context, dialogData, connection);
        if (dialogType == null) {
            return null;
        }

        return Dialog.create(builder -> builder.empty()
                .base(dialogBase)
                .type(dialogType));
    }

    public DialogType getDialogType(TagContext context, DialogData dialogData, PlayerCommonConnection connection) {
        String type = getString("base.type");
        if (type == null) {
            Debug.echoError("Dialog script '" + getName() + "' is missing a required 'base.type'!");
            return null;
        }

        return switch (CoreUtilities.toLowerCase(type)) {
            case "confirm" -> {
                ActionButton yes = createActionButton("yes", getConfigurationSection("yes"), context);
                ActionButton no = createActionButton("no", getConfigurationSection("no"), context);
                if (yes == null || no == null) {
                    yield null;
                }
                yield DialogType.confirmation(yes, no);
            }
            case "list" -> {
                if (!containsScriptSection("dialogs")) {
                    Debug.echoError("Dialog script '" + getName() + "' is missing a required 'dialogs'");
                    yield null;
                }
                YamlConfiguration config = getConfigurationSection("base");
                Integer columns = getInt(config, "columns", context);
                Integer buttonWidth = getInt(config, "button width", context);

                List<Dialog> dialogs = new ArrayList<>();
                for (String id : getStringList("dialogs")) {
                    DialogScriptContainer container = byName(id);
                    if (container == null) {
                        Debug.echoError("Invalid dialog script: '" + id + "' (missing, or not a 'dialog' script)");
                        continue;
                    }
                    Dialog dialog = container.getDialogFrom(context, connection);
                    if (dialog == null) {
                        Debug.echoError("Failed to construct dialog script '" + id + "' inside list dialog '" + getName() + "'");
                        continue;
                    }
                    dialogs.add(dialog);
                }
                RegistrySet<@NotNull Dialog> registrySet = RegistrySet.valueSet(RegistryKey.DIALOG, dialogs);
                DialogListType.Builder dialogList = DialogType.dialogList(registrySet);
                ActionButton exitButton = createExitButton(context);
                if (columns != null) {
                    dialogList.columns(columns);
                }
                if (buttonWidth != null) {
                    dialogList.buttonWidth(buttonWidth);
                }
                if (exitButton != null) {
                    dialogList.exitAction(exitButton);
                }
                yield dialogList.build();
            }
            case "notice" -> {
                ActionButton actionButton = createActionButton("button", getConfigurationSection("button"), context);
                yield (actionButton == null) ? DialogType.notice() : DialogType.notice(actionButton);
            }
            case "multi" -> {
                Integer columns = getInt(getContents(), "base.columns", context);
                ActionButton exitButton = createExitButton(context);
                List<ActionButton> actionButtons = createActionButtons(context, dialogData.configurationMap.get("buttons"));
                if (actionButtons == null) {
                    Debug.echoError("Dialog script '" + getName() + "' is missing a required 'buttons'");
                    yield null;
                }
                MultiActionType.Builder multiActionType = DialogType.multiAction(actionButtons);
                if (columns != null) {
                    multiActionType.columns(columns);
                }
                if (exitButton != null) {
                    multiActionType.exitAction(exitButton);
                }
                yield multiActionType.build();
            }
            default -> {
                Debug.echoError("Unknown dialog type: " + type);
                yield null;
            }
        };
    }

    public void showTo(PlayerCommonConnection connection, TagContext context) {
        Dialog dialog = getDialogFrom(context, connection);
        if (dialog == null) {
            Debug.echoError("Failed to show dialog.");
            return;
        }
        if (connection instanceof PlayerConfigurationConnection configurationConnection) {
            configurationConnection.getAudience().showDialog(dialog);
        } else if (connection instanceof PlayerGameConnection gameConnection) {
            gameConnection.getPlayer().showDialog(dialog);
        }
    }

    public DialogBase getDialogBase(TagContext context, DialogData dialogData) {
        Component title = getComponent(getContents(), "base.title", context);
        if (title == null) {
            Debug.echoError("Dialog script '" + getName() + "' is missing a required 'base.title'!");
            return null;
        }

        Component externalTitle = getComponent(getContents(), "base.external title", context);
        Boolean canCloseWithEscape = getBool(getContents(), "base.can close with escape", context, true);

        DialogBase.Builder baseBuilder = DialogBase.builder(title)
                .canCloseWithEscape(canCloseWithEscape)
                .externalTitle(externalTitle)
                .pause(false);

        inputs(baseBuilder, dialogData, context);
        bodies(baseBuilder, dialogData.configurationMap.get("bodies"), context);

        if (contains("base.after action")) {
            String action = getString(getContents(), "base.after action", context).toUpperCase();
            DialogBase.DialogAfterAction afterAction = switch (action) {
                case "NONE" -> DialogBase.DialogAfterAction.NONE;
                case "WAIT_FOR_RESPONSE" -> DialogBase.DialogAfterAction.WAIT_FOR_RESPONSE;
                default -> {
                    if (!action.isEmpty() && !action.equals("CLOSE")) {
                        Debug.echoError("Dialog script '" + getName() + "' has an invalid 'base.after action' value: '" + action + "'.");
                    }
                    yield DialogBase.DialogAfterAction.CLOSE;
                }
            };
            baseBuilder.afterAction(afterAction);
        }

        DialogScriptHelper.put(dialogData.connection, getName(), dialogData);

        return baseBuilder.build();
    }

    private void bodies(DialogBase.Builder baseBuilder, YamlConfiguration bodiesSection, TagContext context) {
        if (bodiesSection == null) return;

        List<DialogBody> bodies = new ArrayList<>();
        for (StringHolder sh : bodiesSection.getKeys(false)) {
            YamlConfiguration objectSection = bodiesSection.getConfigurationSection(sh.str);
            if (objectSection == null || !checkCondition(objectSection, context)) continue;

            if (!objectSection.contains("type")) {
                Debug.echoError("Dialog script '" + getName() + "' has an object without a specified type!");
                continue;
            }

            String type = CoreUtilities.toLowerCase(objectSection.getString("type"));
            switch (type) {
                case "message" -> {
                    PlainMessageDialogBody plainMessageDialogBody = createPlainMessageDialogBody(objectSection, context);
                    if (plainMessageDialogBody != null) {
                        bodies.add(plainMessageDialogBody);
                    }
                }
                case "item" -> {
                    if (!objectSection.contains("item")) {
                        Debug.echoError("Dialog script '" + getName() + "' has an object without a specified item!");
                        continue;
                    }
                    String raw = getString(objectSection, "item", context);
                    ItemTag itemTag = ItemTag.valueOf(raw, context);
                    if (itemTag == null) {
                        Debug.echoError(raw + " is not valid ItemTag.");
                        continue;
                    }
                    ItemStack itemStack = itemTag.getItemStack();
                    Integer width = getInt(objectSection, "width", context);
                    Integer height = getInt(objectSection, "height", context);
                    Boolean showTooltip = getBool(objectSection, "show tooltip", context, null);
                    Boolean showDecorations = getBool(objectSection, "show decorations", context, null);
                    YamlConfiguration description = objectSection.getConfigurationSection("description");

                    ItemDialogBody.Builder builder = DialogBody.item(itemStack);
                    if (width != null) {
                        builder.width(width);
                    }
                    if (height != null) {
                        builder.height(height);
                    }
                    if (showTooltip != null) {
                        builder.showTooltip(showTooltip);
                    }
                    if (showDecorations != null) {
                        builder.showDecorations(showDecorations);
                    }
                    if (description != null) {
                        PlainMessageDialogBody plainMessageDialogBody = createPlainMessageDialogBody(description, context);
                        if (plainMessageDialogBody != null) {
                            builder.description(plainMessageDialogBody);
                        }
                    }
                    bodies.add(builder.build());
                }
            }
        }
        baseBuilder.body(bodies);
    }

    private void inputs(DialogBase.Builder baseBuilder, DialogData dialogData, TagContext context) {
        YamlConfiguration inputsSection = dialogData.configurationMap.get("inputs");
        if (inputsSection == null) return;

        Map<String, InputType> inputTypeMap = new HashMap<>();
        List<DialogInput> inputs = new ArrayList<>();
        for (StringHolder sh : inputsSection.getKeys(false)) {
            YamlConfiguration objectSection = inputsSection.getConfigurationSection(sh.str);
            if (objectSection == null || !checkCondition(objectSection, context)) continue;
            if (!objectSection.contains("type")) {
                Debug.echoError("Dialog script '" + getName() + "' has an object without a specified type!");
                continue;
            }
            if (!objectSection.contains("label")) {
                Debug.echoError("Dialog script '" + getName() + "' is missing a required 'label' for input '" + sh.str + "'.");
                continue;
            }

            String key = objectSection.getString("key", sh.str);
            Component label = getComponent(objectSection, "label", context);

            InputType type = parseInput(objectSection.getString("type"));
            if (type == null) {
                continue;
            }

            DialogInput input = switch (type) {
                case TEXT -> createTextInput(key, label, objectSection, context);
                case BOOLEAN -> createBooleanInput(key, label, objectSection, context);
                case NUMBER -> createNumberRangeInput(key, label, objectSection, context);
                case SINGLE -> createSingleOptionInput(key, label, objectSection, context);
            };

            if (input != null) {
                inputTypeMap.put(key, type);
                inputs.add(input);
            }
        }

        dialogData.inputs = inputTypeMap;
        baseBuilder.inputs(inputs);
    }

    private PlainMessageDialogBody createPlainMessageDialogBody(YamlConfiguration section, TagContext context) {
        Component message = getComponent(section, "message", context);
        if (message == null) {
            Debug.echoError("Dialog script '" + getName() + "' has an object without a specified message!");
            return null;
        }
        Integer width = getInt(section, "width", context);
        if (width != null) {
            return DialogBody.plainMessage(message, width);
        }
        return DialogBody.plainMessage(message);
    }

    @SuppressWarnings("PatternValidation")
    public Key buttonKey(String buttonPath) {
        return Key.key("denizen", keyPart(getName()) + "/" + keyPart(buttonPath));
    }

    public static String keyPart(String text) {
        return INVALID_KEY_CHARS.matcher(CoreUtilities.toLowerCase(text)).replaceAll("_");
    }

    public static YamlConfiguration findSection(YamlConfiguration parent, String key) {
        if (parent == null) {
            return null;
        }
        for (StringHolder name : parent.getKeys(false)) {
            if (keyPart(name.str).equals(key)) {
                return parent.getConfigurationSection(name.str);
            }
        }
        return null;
    }

    public static DialogScriptContainer byName(String name) {
        ScriptContainer container = ScriptRegistry.getScriptContainer(name);
        return container instanceof DialogScriptContainer dialog ? dialog : null;
    }

    private List<ActionButton> createActionButtons(TagContext context, YamlConfiguration buttonsSection) {
        if (buttonsSection == null) {
            return null;
        }

        List<ActionButton> actionButtons = new ArrayList<>();
        for (StringHolder objectKey : buttonsSection.getKeys(false)) {
            ActionButton actionButton = createActionButton("buttons." + objectKey.str, buttonsSection.getConfigurationSection(objectKey.str), context);
            if (actionButton != null) {
                actionButtons.add(actionButton);
            }
        }
        return actionButtons;
    }

    private ActionButton createExitButton(TagContext context) {
        YamlConfiguration base = getConfigurationSection("base");
        YamlConfiguration inBase = base == null ? null : base.getConfigurationSection("exit button");
        if (inBase != null) {
            return createActionButton("base.exit button", inBase, context);
        }
        return createActionButton("exit button", getConfigurationSection("exit button"), context);
    }

    private ActionButton createActionButton(String path, YamlConfiguration section, TagContext context) {
        if (section == null || !checkCondition(section, context)) {
            return null;
        }

        Component label = getComponent(section, "label", context);
        if (label == null) {
            Debug.echoError("Dialog script '" + getName() + "' is missing a required 'label' in '" + path + "'");
            return null;
        }

        Component tooltip = getComponent(section, "tooltip", context);
        Integer width = getInt(section, "width", context);
        ActionButton.Builder actionButton = ActionButton.builder(label);

        if (tooltip != null) {
            actionButton.tooltip(tooltip);
        }
        if (width != null) {
            actionButton.width(width);
        }

        DialogAction action = null;
        String type = CoreUtilities.toUpperCase(getString(section, "type", context, "SCRIPT"));
        switch (type) {
            case "SCRIPT" -> action = DialogAction.customClick(buttonKey(path), null);
            case "RUN_COMMAND" -> {
                String command = getString(section, "command", context);
                if (command != null) {
                    action = DialogAction.staticAction(ClickEvent.runCommand(command));
                }
            }
            case "OPEN_URL" -> {
                String url = getString(section, "url", context);
                if (url != null) {
                    action = DialogAction.staticAction(ClickEvent.openUrl(url));
                }
            }
            case "COPY_TO_CLIPBOARD" -> {
                String text = getString(section, "text", context);
                if (text != null) {
                    action = DialogAction.staticAction(ClickEvent.copyToClipboard(text));
                }
            }
            default -> Debug.echoError("Dialog script '" + getName() + "' has an unknown button type '" + type + "' in '" + path + "'.");
        }

        actionButton.action(action);
        return actionButton.build();
    }

    private DialogInput createTextInput(String key, Component label, YamlConfiguration config, TagContext context) {
        TextDialogInput.Builder builder = DialogInput.text(key, label);
        Integer width = getInt(config, "width", context);
        Integer maxLength = getInt(config, "max length", context);
        String initial = getString(config, "initial", context);
        Boolean labelVisible = getBool(config, "label visible", context, null);


        if (width != null) {
            builder.width(width);
        }
        if (maxLength != null) {
            builder.maxLength(maxLength);
        }
        if (labelVisible != null) {
            builder.labelVisible(labelVisible);
        }
        if (initial != null) {
            builder.initial(initial);
        }

        if (config.contains("multiline options")) {
            Integer maxLines = getInt(config, "multiline options.max lines", context);
            Integer height = getInt(config, "multiline options.height", context);
            builder.multiline(TextDialogInput.MultilineOptions.create(maxLines, height));
        }

        return builder.build();
    }

    private DialogInput createBooleanInput(String key, Component label, YamlConfiguration config, TagContext context) {
        boolean initial = CoreUtilities.equalsIgnoreCase(getString(config, "initial", context, "false"), "true");

        String onTrue = getString(config, "on true", context, "true");
        String onFalse = getString(config, "on false", context, "false");

        return DialogInput.bool(key, label, initial, onTrue, onFalse);
    }

    private DialogInput createNumberRangeInput(String key, Component label, YamlConfiguration config, TagContext context) {
        Float start = getFloat(config, "start", context);
        Float end = getFloat(config, "end", context);
        if (start == null || end == null) {
            Debug.echoError("Dialog script '" + getName() + "' input '" + key + "' is missing required 'start' and 'end' values.");
            return null;
        }

        Float step = getFloat(config, "step", context);
        Float initial = getFloat(config, "initial", context);
        Integer width = getInt(config, "width", context);
        String labelFormat = getString(config, "label format", context);
        NumberRangeDialogInput.Builder builder = DialogInput.numberRange(key, label, start, end);

        builder.step(step);

        if (initial != null && initial >= start && initial <= end) {
            builder.initial(initial);
        }
        if (width != null) {
            builder.width(width);
        }
        if (labelFormat != null) {
            builder.labelFormat(labelFormat);
        }

        return builder.build();
    }

    private DialogInput createSingleOptionInput(String key, Component label, YamlConfiguration config, TagContext context) {
        YamlConfiguration optionsSection = config.getConfigurationSection("options");
        if (optionsSection == null) {
            Debug.echoError("Dialog script '" + getName() + "' input '" + key + "' is missing required 'options' list.");
            return null;
        }

        Set<StringHolder> objectKeys = optionsSection.getKeys(false);
        List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>(objectKeys.size());

        for (StringHolder optionKey : objectKeys) {
            YamlConfiguration optionSection = optionsSection.getConfigurationSection(optionKey.str);
            if (optionSection == null) continue;

            Component display = null;
            if (optionSection.contains("display")) {
                display = getComponent(optionSection, "display", context);
            }
            String id = getString(optionSection, "id", context, optionKey.str);
            boolean initial = getBool(optionSection, "initial", context, false);
            entries.add(SingleOptionDialogInput.OptionEntry.create(id, display, initial));
        }

        SingleOptionDialogInput.Builder builder = DialogInput.singleOption(key, label, entries);

        Integer width = getInt(config, "width", context);
        Boolean visible = getBool(config, "label visible", context, null);

        if (width != null) {
            builder.width(width);
        }
        if (visible != null) {
            builder.labelVisible(visible);
        }

        return builder.build();
    }

    private Boolean checkCondition(YamlConfiguration config, TagContext context) {
        if (!config.contains("condition")) {
            return true;
        }
        String condition = TagManager.tag(config.getString("condition"), context);
        return condition.equalsIgnoreCase("true");
    }

    private Component getComponent(YamlConfiguration config, String path, TagContext context) {
        if (!config.contains(path)) {
            return null;
        }
        List<String> lines = config.getStringList(path);
        String raw = lines == null ? config.getString(path) : String.join("\n", lines.stream().map(ScriptBuilder::stripLinePrefix).toList());
        return Compatibility.get().parse(TagManager.tag(raw, context));
    }

    private Float getFloat(YamlConfiguration config, String path, TagContext context) {
        if (!config.contains(path)) {
            return null;
        }
        String text = TagManager.tag(config.getString(path), context);
        try {
            return Float.parseFloat(text);
        } catch (NumberFormatException ignored) {}
        Debug.echoError(text + " is not a valid float.");
        return null;
    }


    private Integer getInt(YamlConfiguration config, String path, TagContext context) {
        if (!config.contains(path)) {
            return null;
        }
        String text = TagManager.tag(config.getString(path), context);
        if (ArgumentHelper.matchesInteger(text)) {
            return Integer.parseInt(text);
        }
        Debug.echoError("Dialog script '" + getName() + "' path '" + path + "' has invalid integer: " + text);
        return null;
    }

    private Boolean getBool(YamlConfiguration config, String path, TagContext context, Boolean def) {
        if (!config.contains(path)) {
            return def;
        }
        String text = TagManager.tag(config.getString(path), context);
        return CoreUtilities.equalsIgnoreCase(text, "true");
    }

    private String getString(YamlConfiguration config, String path, TagContext context, String def) {
        if (!config.contains(path)) {
            return def;
        }
        return TagManager.tag(config.getString(path), context);
    }

    private String getString(YamlConfiguration config, String path, TagContext context) {
        return getString(config, path, context, null);
    }

    public static List<ScriptEntry> cleanDup(ScriptEntryData data, ScriptEntrySet set) {
        if (set == null) {
            return null;
        }
        set = set.duplicate();
        for (ScriptEntry entry : set.entries) {
            entry.entryData = data.clone();
            entry.updateContext();
            entry.entryData.scriptEntry = entry;
        }
        return set.entries;
    }

    public List<ScriptEntry> getEntries(YamlConfiguration section, ScriptEntryData data, String path) {
        if (path == null) {
            path = "script";
        }
        return cleanDup(data, getSetFor(section, path));
    }

    public ScriptEntrySet getSetFor(YamlConfiguration section, String path) {
        List<Object> stringEntries = section.getList(path);
        if (stringEntries == null || stringEntries.isEmpty()) {
            return null;
        }
        List<ScriptEntry> entries = ScriptBuilder.buildScriptEntries(stringEntries, this, null);
        if (entries == null) {
            return null;
        }
        return new ScriptEntrySet(entries);
    }

}