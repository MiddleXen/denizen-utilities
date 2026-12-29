package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.bridges.bettermodel.HiddenLimbs;
import kr.toxicity.model.api.event.ModelSpawnAtPlayerEvent;

public class BMModelSpawnsScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model spawns for player
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Cancellable true
    //
    // @Triggers when a BetterModel model starts being shown to a player, for example when the player comes close enough.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    //
    // @Player Always.
    // -->

    public BMModelSpawnsScriptEvent() {
        registerCouldMatcher("bm model spawns for player");
    }

    @Override
    protected void subscribe() {
        listen(ModelSpawnAtPlayerEvent.class, spawned -> {
            if (HiddenLimbs.isHidden(spawned.getTracker(), spawned.getPlayer().uuid())) {
                return;
            }
            BMModelSpawnsScriptEvent event = create(BMModelSpawnsScriptEvent.class, spawned.getTracker(), null, BetterModelUtils.bukkit(spawned.getPlayer()));
            if (fireNow(BMModelSpawnsScriptEvent.class, event).cancelled) {
                spawned.setCancelled(true);
            }
        });
    }
}
