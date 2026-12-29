package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.event.CreateDummyTrackerEvent;
import kr.toxicity.model.api.event.CreateEntityTrackerEvent;
import kr.toxicity.model.api.tracker.Tracker;

public class BMModelCreatedScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model created
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Triggers when a BetterModel model is attached to an entity or summoned at a location.
    // Fires one tick later, when the model is ready to be used.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that was created.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // -->

    public BMModelCreatedScriptEvent() {
        registerCouldMatcher("bm model created");
    }

    @Override
    protected void subscribe() {
        listen(CreateEntityTrackerEvent.class, event -> created(event.tracker()));
        listen(CreateDummyTrackerEvent.class, event -> created(event.tracker()));
    }

    private void created(Tracker tracker) {
        MainThread.runLater(() -> {
            if (!tracker.isClosed()) {
                create(BMModelCreatedScriptEvent.class, tracker, null, null).fire();
            }
        });
    }
}
