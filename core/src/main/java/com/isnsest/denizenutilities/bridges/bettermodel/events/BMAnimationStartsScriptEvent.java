package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.entity.Player;

public class BMAnimationStartsScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm animation starts
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    // @Switch animation:<animation> to only run the event if the animation name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when an animation played with the bmstate or bmlimb command starts.
    // Animations that BetterModel plays by itself, such as idle and walk, do not fire this event.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that plays the animation.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.animation> returns the name of the animation.
    //
    // @Player When the animation is played for a specific player, or by the bmlimb command.
    // -->

    private static BMAnimationStartsScriptEvent instance;

    public String animation;

    public BMAnimationStartsScriptEvent() {
        instance = this;
        registerCouldMatcher("bm animation starts");
        registerSwitches("animation");
    }

    public static void fire(Tracker tracker, String animation, Player player) {
        BMAnimationStartsScriptEvent event = instance.create(BMAnimationStartsScriptEvent.class, tracker, null, player);
        event.animation = animation;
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
        return name.equals("animation") ? new ElementTag(animation) : super.getContext(name);
    }
}
