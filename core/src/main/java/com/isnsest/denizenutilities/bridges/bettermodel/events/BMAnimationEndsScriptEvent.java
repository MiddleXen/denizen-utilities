package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.entity.Player;

public class BMAnimationEndsScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm animation ends
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    // @Switch animation:<animation> to only run the event if the animation name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when an animation played with the bmstate or bmlimb command ends.
    // Animations that BetterModel plays by itself, such as idle and walk, do not fire this event.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that plays the animation.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.animation> returns the name of the animation.
    // <context.reason> returns why the animation ended: finished, stopped (by a script), replaced (played again) or removed (its model was removed, or the player it was played for left).
    //
    // @Player When the animation is played for a specific player, or by the bmlimb command.
    // -->

    private static BMAnimationEndsScriptEvent instance;

    public String animation;
    public String reason;

    public BMAnimationEndsScriptEvent() {
        instance = this;
        registerCouldMatcher("bm animation ends");
        registerSwitches("animation");
    }

    public static void fire(Tracker tracker, String animation, Player player, String reason) {
        BMAnimationEndsScriptEvent event = instance.create(BMAnimationEndsScriptEvent.class, tracker, null, player);
        event.animation = animation;
        event.reason = reason;
        MainThread.fire(event);
    }

    @Override
    protected void subscribe() {
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "animation", animation)) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "animation" -> new ElementTag(animation);
            case "reason" -> new ElementTag(reason);
            default -> super.getContext(name);
        };
    }
}
