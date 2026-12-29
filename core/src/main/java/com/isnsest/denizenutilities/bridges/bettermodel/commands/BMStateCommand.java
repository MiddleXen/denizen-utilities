package com.isnsest.denizenutilities.bridges.bettermodel.commands;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizencore.objects.core.DurationTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.ListTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.scripts.commands.generator.*;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.bridges.bettermodel.ModelAnimations;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.data.blueprint.BlueprintAnimation;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.util.function.BonePredicate;
import kr.toxicity.model.api.util.function.FloatSupplier;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils.parseLoop;

public class BMStateCommand extends AbstractCommand {

    // <--[command]
    // @Name bmstate
    // @Syntax bmstate [model:<BMActiveModelTag>] (state:<animation>) (bones:<list>) (players:<list>) (loop:<mode>) (speed:<#.#>) (lerp:<duration>) (priority:<#>) (replace:<animation>) (override) (remove)
    // @Required 2
    // @Maximum 11
    // @Short Manages animation states for specific bones in a BetterModel.
    // @Group denizen-utilities
    // @Plugin denizen-utilities, BetterModel
    //
    // @Description
    // Starts, stops, or modifies animations for a specific model.
    // You can target specific bones using the 'bones' argument; otherwise, the animation applies to the entire model.
    // Available loop modes: PLAY_ONCE (the default), LOOP, HOLD_ON_LAST.
    // Use 'players' to play the animation only for the listed players. The others keep seeing the model as it was.
    // Animation signals, such as <@link event bm animation signal>, do not fire for such animations.
    // Before BetterModel 3.9.0, such an animation only moves while someone else looks at the model too.
    // Use 'lerp' to blend into the animation, and out of it, over the given time. The default is one tick.
    // When several animations play on the same bones, the one with the highest 'priority' is shown. The default is 0.
    // Use 'override' to leave the bones that this animation does not move to the other animations. Without it, they return to their default pose,
    // unless the override option of the animation is on in Blockbench.
    // Animation signals, such as <@link event bm animation signal>, do not fire for an animation played with 'override'.
    // Use the 'remove' switch to stop the specified animation (or all animations if no state is provided).
    //
    // Use 'replace' to put the animation in place of another one, for example of the built-in 'walk' or 'idle'.
    // The model then plays the new animation by itself whenever it would play the old one. It loops unless 'loop' is specified,
    // and keeps the speed of the old animation unless 'speed' is specified.
    // To undo it, replace the animation with itself. <@link tag BMActiveModelTag.running_animation> keeps returning the old name.
    // Animation start and end events do not fire for the replacement. It is always for everyone, so 'players' cannot be used with it.
    //
    // @Usage
    // Use to start a looping 'walk' animation on a model at 1.2x speed.
    // - bmstate model:<[my_model]> state:walk loop:LOOP speed:1.2
    //
    // @Usage
    // Use to play an animation only on the model's 'head' and 'waist' bones.
    // - bmstate model:<[my_model]> state:nod bones:head|waist loop:PLAY_ONCE
    //
    // @Usage
    // Use to make a model walk in a battle pose, and later in the normal one.
    // - bmstate model:<[my_model]> state:battle_walk replace:walk
    // - bmstate model:<[my_model]> state:walk replace:walk
    //
    // @Usage
    // Use to stop the 'walk' animation on a model.
    // - bmstate model:<[my_model]> state:walk remove
    // -->

    public BMStateCommand() {
        setName("bmstate");
        setSyntax("bmstate [model:<BMModelTag>] [state:<animation>] (bones:<list>) (players:<list>) (loop:<PLAY_ONCE|LOOP|HOLD>) (speed:<#.#>) (lerp:<duration>) (priority:<#>) (replace:<animation>) (override) (remove)");
        setRequiredArguments(2, 11);
        autoCompile();
    }

    @Override
    public void addCustomTabCompletions(TabCompletionsBuilder tab) {
        tab.addWithPrefix("loop:", List.of("PLAY_ONCE", "LOOP", "HOLD_ON_LAST"));
        tab.add("override");
        tab.add("remove");
    }

    public static void autoExecute(ScriptEntry scriptEntry,
                                   @ArgName("model") @ArgPrefixed BMActiveModelTag modelTag,
                                   @ArgName("state") @ArgPrefixed @ArgDefaultNull ElementTag animation,
                                   @ArgName("bones") @ArgPrefixed @ArgDefaultNull ListTag bones,
                                   @ArgName("players") @ArgPrefixed @ArgDefaultNull @ArgSubType(PlayerTag.class) List<PlayerTag> players,
                                   @ArgName("loop") @ArgPrefixed @ArgDefaultNull ElementTag loopMode,
                                   @ArgName("speed") @ArgPrefixed @ArgDefaultNull ElementTag speed,
                                   @ArgName("lerp") @ArgPrefixed @ArgDefaultNull DurationTag lerp,
                                   @ArgName("priority") @ArgDefaultText("0") @ArgPrefixed ElementTag priority,
                                   @ArgName("replace") @ArgPrefixed @ArgDefaultNull ElementTag replace,
                                   @ArgName("override") boolean override,
                                   @ArgName("remove") boolean remove) {

        Tracker tracker = modelTag.getModelTracker();

        if (tracker.isClosed()) {
            Debug.echoError(scriptEntry, "Model tracker is inactive or the entity has been removed.");
            return;
        }

        Predicate<RenderedBone> boneFilter = (bones == null || bones.isEmpty())
                ? (b -> true)
                : (b -> bones.contains(b.name().name()));

        BonePredicate bonePredicate = BonePredicate.of(BonePredicate.TRUE.applyAtChildren(), boneFilter);

        Set<String> boneNames = bones == null || bones.isEmpty() ? null : Set.copyOf(bones);
        List<Player> viewers = null;
        if (players != null) {
            viewers = new ArrayList<>();
            for (PlayerTag player : players) {
                if (player.getPlayerEntity() == null) {
                    Debug.echoError(scriptEntry, "Cannot change the animation for '" + player.getName() + "': the player is not online.");
                    continue;
                }
                viewers.add(player.getPlayerEntity());
            }
            if (viewers.isEmpty()) {
                return;
            }
        }

        if (remove) {
            for (Player viewer : viewers == null ? Collections.<Player>singletonList(null) : viewers) {
                handleRemove(tracker, animation, bonePredicate, boneNames, viewer);
            }
            return;
        }

        if (animation == null) {
            Debug.echoError(scriptEntry, "The 'state:' argument is required to start an animation.");
            return;
        }

        BlueprintAnimation blueprint = tracker.renderer().animation(animation.asString()).orElse(null);
        if (blueprint == null) {
            Debug.echoError(scriptEntry, "Animation '" + animation.asString() + "' was not found in model '" + tracker.name() + "'.");
            return;
        }

        AnimationIterator.Type type = loopMode == null ? replace == null ? AnimationIterator.Type.PLAY_ONCE : AnimationIterator.Type.LOOP : parseLoop(loopMode.asString());
        AnimationModifier.Builder builder = AnimationModifier.builder()
                .type(type)
                .speed(speed == null ? replace == null ? FloatSupplier.of(1) : null : FloatSupplier.of(speed.asFloat()))
                .priority(priority.asInt())
                .override(override ? true : null);
        if (lerp != null) {
            builder.start(lerp.getTicksAsInt()).end(lerp.getTicksAsInt());
        }
        AnimationModifier modifier = builder.build();

        if (replace != null) {
            if (viewers != null) {
                Debug.echoError(scriptEntry, "The 'replace:' argument changes the model for everyone, so it cannot be used together with 'players:'.");
                return;
            }
            if (tracker.renderer().animation(replace.asString()).isEmpty()) {
                Debug.echoError(scriptEntry, "Animation '" + replace.asString() + "' was not found in model '" + tracker.name() + "'.");
                return;
            }
            tracker.getPipeline().matchAnimation((bone, state) ->
                    (boneNames == null || boneNames.contains(bone.name().name())) && bone.replaceAnimation(state, replace.asString(), blueprint, modifier));
            return;
        }

        for (Player viewer : viewers == null ? Collections.<Player>singletonList(null) : viewers) {
            ModelAnimations.play(tracker, blueprint, modifier, boneNames, viewer);
        }
    }

    private static void handleRemove(Tracker tracker, ElementTag animation, Predicate<RenderedBone> predicate, Set<String> bones, Player viewer) {
        if (animation == null) {
            tracker.renderer().animations().keySet().forEach(anim -> ModelAnimations.stop(tracker, predicate, anim, bones, viewer));
        } else {
            ModelAnimations.stop(tracker, predicate, animation.asString(), bones, viewer);
        }
    }
}
