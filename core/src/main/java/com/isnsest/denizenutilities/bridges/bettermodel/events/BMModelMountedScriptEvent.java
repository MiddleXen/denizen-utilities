package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizencore.objects.ObjectTag;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class BMModelMountedScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model mounted
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    // @Switch bone:<bone> to only run the event if the name of the seat bone matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Cancellable true
    //
    // @Triggers when an entity mounts a seat bone of a BetterModel model.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag.
    // <context.bone> returns the BMBoneTag of the seat.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.passenger> returns the EntityTag that mounts the seat.
    //
    // @Player When the passenger is a player.
    // -->

    public static BMModelMountedScriptEvent instance;

    private static PlatformEntity rejected;

    public EntityTag passenger;

    public BMModelMountedScriptEvent() {
        instance = this;
        registerCouldMatcher("bm model mounted");
        registerSwitches("bone");
    }

    static boolean isRejected(PlatformEntity entity) {
        return rejected == entity && Bukkit.isPrimaryThread();
    }

    @Override
    protected void subscribe() {}

    public void mounted(Tracker tracker, RenderedBone seat, HitBox hitBox, PlatformEntity entity) {
        EntityTag passenger = entityTag(entity);
        BMModelMountedScriptEvent event = create(BMModelMountedScriptEvent.class, tracker, seat,
                passenger != null && passenger.getBukkitEntity() instanceof Player player ? player : null);
        event.passenger = passenger;
        if (fireNow(BMModelMountedScriptEvent.class, event).cancelled) {
            rejected = entity;
            try {
                hitBox.dismount(entity);
            } finally {
                rejected = null;
            }
        }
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
