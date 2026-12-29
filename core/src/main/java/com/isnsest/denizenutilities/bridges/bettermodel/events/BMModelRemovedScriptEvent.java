package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.event.CloseTrackerEvent;

public class BMModelRemovedScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model removed
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when a BetterModel model is removed, for example by a script, with its entity, or by a BetterModel reload.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that was removed.
    // <context.entity> returns the EntityTag the model was attached to, if any.
    // <context.reason> returns why the model was removed: remove (by a script, a plugin or with its entity), despawn, plugin_disable,
    // or reload (BetterModel was reloaded, the model is created again right after).
    // -->

    public String reason;

    public BMModelRemovedScriptEvent() {
        registerCouldMatcher("bm model removed");
    }

    @Override
    protected void subscribe() {
        listen(CloseTrackerEvent.class, closed -> {
            BMModelRemovedScriptEvent event = create(BMModelRemovedScriptEvent.class, closed.tracker(), null, null);
            event.reason = BetterModelUtils.closeReason(closed);
            MainThread.fire(event);
        });
    }

    @Override
    public ObjectTag getContext(String name) {
        return name.equals("reason") ? new ElementTag(reason) : super.getContext(name);
    }
}
