package com.isnsest.denizenutilities.bridges.bettermodel;

import com.google.common.collect.MapMaker;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.event.ModelSpawnAtPlayerEvent;
import kr.toxicity.model.api.nms.PlayerChannelHandler;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import kr.toxicity.model.api.tracker.Tracker;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HiddenLimbs {

    private static final Map<Tracker, Set<UUID>> HIDDEN = new MapMaker().weakKeys().makeMap();

    private HiddenLimbs() {}

    public static void register() {
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), ModelSpawnAtPlayerEvent.class, event -> {
            if (isHidden(event.getTracker(), event.getPlayer().uuid())) {
                event.setCancelled(true);
            }
        });
    }

    public static void prepare(@NotNull EntityTracker tracker, @NotNull Set<UUID> players) {
        HIDDEN.put(tracker, Set.copyOf(players));
    }

    public static void update(@NotNull EntityTracker tracker, @NotNull Set<UUID> players) {
        prepare(tracker, players);
        EntityTrackerRegistry registry = tracker.registry();
        List<PlayerChannelHandler> changed = registry.viewedPlayer().filter(viewer -> tracker.isSpawned(viewer.uuid()) == isHidden(tracker, viewer.uuid())).toList();
        for (PlayerChannelHandler viewer : changed) {
            registry.remove(viewer.player());
            registry.spawn(viewer.player());
        }
    }

    public static boolean isHidden(@NotNull Tracker tracker, @NotNull UUID player) {
        return HIDDEN.getOrDefault(tracker, Set.of()).contains(player);
    }
}
