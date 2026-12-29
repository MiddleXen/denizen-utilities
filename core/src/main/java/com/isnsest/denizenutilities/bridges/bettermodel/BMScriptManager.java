package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptRegistry;
import com.denizenscript.denizencore.scripts.containers.core.TaskScriptContainer;
import com.denizenscript.denizencore.utilities.ScriptUtilities;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.bridges.bettermodel.events.BMAnimationSignalScriptEvent;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.script.AnimationScript;

import java.util.Map;

public class BMScriptManager {

    // <--[language]
    // @name BetterModel Animation Scripts
    // @group denizen-utilities
    // @plugin denizen-utilities, BetterModel
    // @description
    // BetterModel allows you to trigger Denizen logic directly from Blockbench animations
    // by placing keyframes on the "Instructions" (Effects) track.
    //
    // To use this, add a keyframe to the "Instructions" track and set its script field
    // using the "denizen:" prefix.
    //
    // Format: denizen:signal_name{metadata}
    //
    // When the animation reaches this keyframe, it will fire the global script event:
    // "on bm animation signal".
    //
    // The signal name 'run' also starts a task script by itself, without any world event:
    // denizen:run{script=knight_strike;damage=8}
    // Every key other than 'script' becomes a definition of the task, and <[model]> is the BMActiveModelTag that plays the animation.
    // The player or NPC that wears the model is linked to the task.
    //
    // METADATA:
    // You can pass parameters inside curly braces {}. These will be available
    // directly in the event context.
    // Example: denizen:strike{damage=5;type=fire}
    // In your script, you can use <context.damage> to get '5' or <context.type> to get 'fire'.
    //
    // CONTEXTS:
    // <context.name> returns the name of the signal (e.g., 'strike').
    // <context.model> returns the BMActiveModelTag that triggered the signal.
    // <context.[key]> returns any metadata value defined in the braces {}.
    //
    // NOTE: This system is for global server-side logic. For per-player visual signals
    // (using the built-in "signal:" prefix), use the "bm player animation signal" event.
    // -->
    public static void register() {
        BetterModel.platform().scriptManager().addBuilder("denizen", data -> {
            final String signal = data.args();
            final var meta = data.metadata();

            if (signal == null || signal.isEmpty()) return AnimationScript.EMPTY;

            return AnimationScript.of(true, tracker -> {
                BMAnimationSignalScriptEvent event = (BMAnimationSignalScriptEvent) BMAnimationSignalScriptEvent.instance.clone();
                event.model = new BMActiveModelTag(tracker);
                event.signal = signal;
                event.metadata = meta;

                event.fire();

                String script = meta.asString("script");
                if (signal.equals("run") && script != null) {
                    runTask(script, meta.toMap(), event.model);
                }
            });
        });
    }

    private static void runTask(String name, Map<String, String> metadata, BMActiveModelTag model) {
        if (!(ScriptRegistry.getScriptContainer(name) instanceof TaskScriptContainer task)) {
            Debug.echoError("Cannot run '" + name + "' from an animation of the model '" + model.getModelTracker().name() + "': there is no task script with that name.");
            return;
        }
        EntityTag entity = model.getEntity();
        ScriptUtilities.createAndStartQueue(task, null, entity == null ? new BukkitScriptEntryData(null, null) : new BukkitScriptEntryData(entity), null, queue -> {
            metadata.forEach((key, value) -> {
                if (!key.equals("script")) {
                    queue.addDefinition(key, new ElementTag(value));
                }
            });
            queue.addDefinition("model", model);
        }, null, null, null, null);
    }

}
