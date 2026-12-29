package com.isnsest.denizenutilities.bridges.bettermodel.commands;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.scripts.commands.generator.*;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.bridges.bettermodel.HiddenLimbs;
import com.isnsest.denizenutilities.bridges.bettermodel.ModelAnimations;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils.parseLoop;

public class BMLimbCommand extends AbstractCommand {

    // <--[command]
    // @Name bmlimb
    // @Syntax bmlimb [target:<entity>] [model:<model>] [animation:<animation>] (loop:<mode>) (hide:<player>|...) (override)
    // @Required 3
    // @Maximum 6
    // @Short Manages BetterModel limb animations for a player.
    // @Group denizen-utilities
    // @Plugin denizen-utilities, BetterModel
    //
    // @Description
    // Plays a specific limb animation for a player or NPC.
    // Available loop modes: PLAY_ONCE (the default), LOOP, HOLD_ON_LAST.
    // See <@link tag server.bm_limbs> for the available models, and <@link tag BMModelTag.animations> for their animations.
    //
    // Use 'hide:' to not show the animation to the given players. They keep seeing the target as usual.
    //
    // Use 'override' to leave the bones that this animation does not move to the other animations. Without it, they return to their default pose,
    // unless the override option of the animation is on in Blockbench.
    // Animation signals, such as <@link event bm animation signal>, do not fire for an animation played with 'override'.
    //
    // @Usage
    // Use to play a waving animation on a player's arm.
    // - bmlimb target:<player> model:player_arm animation:wave loop:PLAY_ONCE
    //
    // @Usage
    // Use to play an animation that the player does not see on themself.
    // - bmlimb target:<player> model:steve animation:roll hide:<player>
    // -->

    public BMLimbCommand() {
        setName("bmlimb");
        setSyntax("bmlimb [target:<player>] [model:<model>] [animation:<animation>] (loop:<ONCE|LOOP|HOLD>) (hide:<player>|...) (override)");
        setRequiredArguments(3, 6);
        autoCompile();
    }

    @Override
    public void addCustomTabCompletions(TabCompletionsBuilder tab) {
        tab.addWithPrefix("model:", BetterModel.limbs().stream().map(ModelRenderer::name).toList());
        tab.addWithPrefix("loop:", List.of("PLAY_ONCE", "LOOP", "HOLD_ON_LAST"));
    }

    public static void autoExecute(ScriptEntry scriptEntry,
                                   @ArgName("target") @ArgPrefixed EntityTag entityTag,
                                   @ArgName("model") @ArgPrefixed ElementTag modelName,
                                   @ArgName("animation") @ArgPrefixed ElementTag animationName,
                                   @ArgName("override") boolean override,
                                   @ArgName("loop") @ArgDefaultText("PLAY_ONCE") @ArgPrefixed ElementTag loopMode,
                                   @ArgName("hide") @ArgPrefixed @ArgDefaultNull @ArgSubType(PlayerTag.class) List<PlayerTag> hide) {

        String model = modelName.asString();
        String animation = animationName.asString();

        if (!BetterModel.limbKeys().contains(model)) {
            Debug.echoError(scriptEntry, "Limb model '" + model + "' not found.");
            return;
        }

        if (!(entityTag.getBukkitEntity() instanceof Player player)) {
            Debug.echoError(scriptEntry, "Target is not a PLAYER/NPC.");
            return;
        }

        AnimationIterator.Type type = parseLoop(loopMode.asString());

        AnimationModifier modifier = AnimationModifier.builder()
                .type(type)
                .override(override ? true : null)
                .build();

        Set<UUID> hidden = new HashSet<>();
        if (hide != null) {
            for (PlayerTag viewer : hide) {
                hidden.add(viewer.getUUID());
            }
        }

        EntityTrackerRegistry registry = BetterModel.registryOrNull(player.getUniqueId());
        EntityTracker running = registry == null ? null : registry.tracker(model);
        if (running != null) {
            HiddenLimbs.update(running, hidden);
        }

        EntityTracker[] limb = {running};
        if (BetterModel.platform().modelManager().animate(BukkitAdapter.adapt(player), model, animation, modifier, created -> {
            limb[0] = created;
            HiddenLimbs.prepare(created, hidden);
        }) && limb[0] != null) {
            ModelAnimations.limbStarted(limb[0], animation, player);
        }
    }
}
