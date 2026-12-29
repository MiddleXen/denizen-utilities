package com.isnsest.denizenutilities.bridges.bettermodel.commands;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.commands.generator.*;
import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.denizenscript.denizencore.utilities.text.StringHolder;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.tracker.TrackerModifier;
import org.bukkit.entity.Entity;

import java.util.Map;
import java.util.Optional;

public class BMModelCommand extends AbstractCommand {

    public BMModelCommand() {
        setName("bmmodel");
        setSyntax("bmmodel [entity:<entity>] [model:<model>] (remove)");
        setRequiredArguments(2, 3);
        autoCompile();
    }

    // <--[command]
    // @Name bmmodel
    // @Syntax bmmodel [entity:<entity>] [model:<model>] (remove)
    // @Required 2
    // @Maximum 3
    // @Short Adds or removes a BetterModel from an entity.
    // @Group denizen-utilities
    // @Plugin denizen-utilities, BetterModel
    //
    // @Description
    // Attaches a specific BetterModel to an entity or removes an existing one.
    // An entity can have multiple models attached at once.
    // Player animation models can be attached too, see <@link tag server.bm_limbs>.
    //
    // You can list mechanisms of the model under the command, see <@link objecttype BMActiveModelTag>.
    // They are applied while the model is being created, before players see it.
    // They are not applied if the entity already has this model.
    //
    // @Usage
    // Use to add a 'dragon' model to an entity.
    // - bmmodel entity:<context.entity> model:dragon
    //
    // @Usage
    // Use to add a model that is bigger and glows from the start.
    // - bmmodel entity:<context.entity> model:dragon:
    //     model_scale: 1.5
    //     glow: true
    //     glow_color: red
    //
    // @Usage
    // Use to remove a model from an entity.
    // - bmmodel entity:<context.entity> model:dragon remove
    // -->

    @Override
    public void addCustomTabCompletions(TabCompletionsBuilder tab) {
        tab.addWithPrefix("model:", BetterModel.models().stream().map(ModelRenderer::name).toList());
        tab.add("remove");
    }

    public static void autoExecute(ScriptEntry scriptEntry,
                                   @ArgName("entity") @ArgPrefixed EntityTag entity,
                                   @ArgName("model") @ArgPrefixed ElementTag model,
                                   @ArgName("remove") boolean remove) {

        String modelName = model.asString();

        var modelRenderer = BetterModel.model(modelName)
                .or(() -> BetterModel.limb(modelName))
                .orElse(null);

        if (modelRenderer == null) {
            Debug.echoError(scriptEntry, "Model '" + modelName + "' is not found.");
            return;
        }

        if (remove) {
            BetterModel.registry(entity.getUUID())
                    .flatMap(reg -> Optional.ofNullable(reg.tracker(modelName)))
                    .ifPresent(Tracker::close);
            return;
        }

        Entity bukkitEntity = entity.getBukkitEntity();
        if (bukkitEntity == null) {
            Debug.echoError(scriptEntry, "Entity '" + entity + "' is not spawned.");
            return;
        }

        MapTag preConfigure = new MapTag();
        if (scriptEntry.internal.yamlSubcontent instanceof Map) {
            MapTag map = (MapTag) CoreUtilities.objectToTagForm(scriptEntry.internal.yamlSubcontent, scriptEntry.getContext(), true, true);
            preConfigure.putAll(map);
        }

        modelRenderer.getOrCreate(
                BukkitAdapter.adapt(bukkitEntity),
                TrackerModifier.DEFAULT,
                (e) -> {
                    if (preConfigure.isEmpty()) return;

                    BMActiveModelTag activeModel = new BMActiveModelTag(e);
                    for (Map.Entry<StringHolder, ObjectTag> entry : preConfigure.entrySet()) {
                        Mechanism mechanism = new Mechanism(entry.getKey().str, entry.getValue(), scriptEntry.getContext());
                        activeModel.adjust(mechanism);
                    }
                }
        );
    }
}