package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.entity.Player;

public class BMModelDismountedScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model dismounted
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    // @Switch bone:<bone> to only run the event if the name of the seat bone matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when an entity dismounts a seat bone of a BetterModel model.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag.
    // <context.bone> returns the BMBoneTag of the seat.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.passenger> returns the EntityTag that dismounts the seat.
    //
    // @Player When the passenger is a player.
    // -->

    public static BMModelDismountedScriptEvent instance;

    public EntityTag passenger;

    public BMModelDismountedScriptEvent() {
        instance = this;
        registerCouldMatcher("bm model dismounted");
        registerSwitches("bone");
    }

    @Override
    protected void subscribe() {}

    public void dismounted(Tracker tracker, RenderedBone seat, PlatformEntity entity) {
        if (BMModelMountedScriptEvent.isRejected(entity)) {
            return;
        }
        EntityTag passenger = entityTag(entity);
        BMModelDismountedScriptEvent event = create(BMModelDismountedScriptEvent.class, tracker, seat,
                passenger != null && passenger.getBukkitEntity() instanceof Player player ? player : null);
        event.passenger = passenger;
        MainThread.fire(event);
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "bone", bone.name().name())) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ObjectTag getContext(String name) {
        return name.equals("passenger") ? passenger : super.getContext(name);
    }
}
