package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.event.ModelDespawnAtPlayerEvent;

public class BMModelDespawnsScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model despawns for player
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when a BetterModel model stops being shown to a player because they moved away or left.
    // When the model itself is removed, <@link event bm model removed> fires instead.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    //
    // @Player Always.
    // -->

    public BMModelDespawnsScriptEvent() {
        registerCouldMatcher("bm model despawns for player");
    }

    @Override
    protected void subscribe() {
        listen(ModelDespawnAtPlayerEvent.class, despawned -> {
            if (despawned.tracker().isSpawned(despawned.player())) {
                MainThread.fire(create(BMModelDespawnsScriptEvent.class, despawned.tracker(), null, BetterModelUtils.bukkit(despawned.player())));
            }
        });
    }
}
