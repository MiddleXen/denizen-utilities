package com.isnsest.denizenutilities.bridges.bettermodel.commands;

import com.denizenscript.denizen.objects.LocationTag;
import com.denizenscript.denizen.tags.BukkitTagContext;
import com.denizenscript.denizen.utilities.Utilities;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.scripts.commands.generator.ArgDefaultNull;
import com.denizenscript.denizencore.scripts.commands.generator.ArgName;
import com.denizenscript.denizencore.scripts.commands.generator.ArgPrefixed;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.bridges.bettermodel.SummonedModels;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.tracker.DummyTracker;

import java.util.Map;

public class BMSummonCommand extends AbstractCommand {

    public BMSummonCommand() {
        setName("bmsummon");
        setSyntax("bmsummon [model:<model>] [location:<location>]/[remove] (hitboxes) (persistent)");
        setRequiredArguments(2, 4);
        autoCompile();
    }

    // <--[command]
    // @Name bmsummon
    // @Syntax bmsummon [model:<model>] [location:<location>]/[remove] (hitboxes) (persistent)
    // @Required 2
    // @Maximum 4
    // @Short Summons a BetterModel model at a location, without an entity.
    // @Group denizen-utilities
    // @Plugin denizen-utilities, BetterModel
    //
    // @Description
    // Shows a model at a location without any entity behind it, for example for props and cutscenes.
    // Players see the model while the chunk it stands in is loaded for them.
    //
    // To move the model, use <@link mechanism BMActiveModelTag.location>.
    // To remove it, give the saved model back to the command with the 'remove' argument.
    //
    // The model stays the same object after 'bettermodel reload'.
    //
    // Use 'hitboxes' to let players click, hit and mount the model. The events are the same as for models on entities:
    // <@link event bm player model interact>, <@link event bm model damaged>, <@link event bm model mounted>.
    // The model needs hitbox or seat bones for that. It has no health, and a rider cannot move it.
    //
    // Use 'persistent' to keep the model after a server restart. It stays the same object, so flags with it keep working.
    // The model, its location and the mechanisms listed under the command are saved. Mechanisms adjusted later are not.
    // If the world or the model file is missing, the model comes back together with them.
    // To delete such a model for good, use the 'remove' argument.
    //
    // You can list mechanisms of the model under the command, like with <@link command bmmodel>.
    // They are applied again when BetterModel is reloaded.
    //
    // @Tags
    // <entry[saveName].summoned_model> returns the BMActiveModelTag of the summoned model.
    //
    // @Usage
    // Use to summon a model in front of the player and turn it into a glowing one.
    // - bmsummon model:blue_wizard location:<player.location.forward_flat[3]> save:wizard:
    //     glow: true
    // - flag server wizard:<entry[wizard].summoned_model>
    //
    // @Usage
    // Use to place a chest that players can click, and that stays after a restart.
    // - bmsummon model:chest location:<[location]> hitboxes persistent save:chest
    //
    // @Usage
    // Use to move the model later.
    // - adjust <server.flag[wizard]> location:<player.location>
    //
    // @Usage
    // Use to remove the model.
    // - bmsummon model:<server.flag[wizard]> remove
    // -->

    @Override
    public void addCustomTabCompletions(TabCompletionsBuilder tab) {
        tab.addWithPrefix("model:", BetterModel.modelKeys());
        tab.add("remove");
        tab.add("hitboxes");
        tab.add("persistent");
    }

    public static void autoExecute(ScriptEntry scriptEntry,
                                   @ArgName("model") @ArgPrefixed ObjectTag model,
                                   @ArgName("location") @ArgPrefixed @ArgDefaultNull LocationTag location,
                                   @ArgName("remove") boolean remove,
                                   @ArgName("hitboxes") boolean hitboxes,
                                   @ArgName("persistent") boolean persistent) {
        if (remove) {
            BMActiveModelTag summoned = model.asType(BMActiveModelTag.class, scriptEntry.context);
            if (summoned == null || !(summoned.getModelTracker() instanceof DummyTracker tracker)) {
                Debug.echoError(scriptEntry, "Cannot remove '" + model + "': it is not a summoned model, or it is already removed.");
                return;
            }
            tracker.close();
            return;
        }
        if (location == null || location.getWorld() == null) {
            Debug.echoError(scriptEntry, "Must specify a valid 'location:' with a world to summon the model at.");
            return;
        }
        ModelRenderer renderer = BetterModel.modelOrNull(model.toString());
        if (renderer == null) {
            Debug.echoError(scriptEntry, "Model '" + model + "' is not found.");
            return;
        }
        MapTag setup = scriptEntry.internal.yamlSubcontent instanceof Map
                ? (MapTag) CoreUtilities.objectToTagForm(scriptEntry.internal.yamlSubcontent, scriptEntry.getContext(), true, true)
                : new MapTag();
        BukkitTagContext context = new BukkitTagContext(Utilities.getEntryPlayer(scriptEntry), Utilities.getEntryNPC(scriptEntry), null, scriptEntry.shouldDebug(), scriptEntry.getScript());
        DummyTracker summoned = SummonedModels.summon(renderer, location, new SummonedModels.Setup(setup, context, hitboxes, persistent));
        if (hitboxes && !SummonedModels.hasHitboxBones(summoned)) {
            Debug.echoError(scriptEntry, "Model '" + model + "' has no hitbox or seat bones, so it cannot be clicked, hit or mounted.");
        }
        scriptEntry.saveObject("summoned_model", new BMActiveModelTag(summoned));
    }
}
