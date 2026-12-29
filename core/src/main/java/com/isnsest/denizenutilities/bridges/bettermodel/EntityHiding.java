package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.core.ListTag;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import kr.toxicity.model.api.nms.PlayerChannelHandler;
import kr.toxicity.model.api.tracker.EntityHideOption;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EntityHiding {

    private static final Set<String> PARTS = Set.of("body", "equipment", "fire", "glowing");

    private EntityHiding() {}

    public static @NotNull ListTag describe(@NotNull EntityHideOption option) {
        ListTag parts = new ListTag();
        if (option.visibility()) {
            parts.add("body");
        }
        if (option.equipment()) {
            parts.add("equipment");
        }
        if (option.fire()) {
            parts.add("fire");
        }
        if (option.glowing()) {
            parts.add("glowing");
        }
        return parts;
    }

    public static void apply(@NotNull Mechanism mechanism, @NotNull EntityTracker tracker, @NotNull ListTag input) {
        Set<String> parts = new HashSet<>();
        for (String part : input) {
            parts.add(CoreUtilities.toLowerCase(part));
        }
        if (parts.equals(Set.of("true"))) {
            parts = PARTS;
        } else if (parts.equals(Set.of("false"))) {
            parts = Set.of();
        } else if (!PARTS.containsAll(parts)) {
            mechanism.echoError("Invalid input '" + input + "': must be 'true', 'false', or a list of 'body', 'equipment', 'fire', 'glowing'.");
            return;
        }
        EntityHideOption option = new EntityHideOption(parts.contains("equipment"), parts.contains("fire"), parts.contains("body"), parts.contains("glowing"));
        if (option.equals(tracker.hideOption())) {
            return;
        }
        tracker.hideOption(option);
        EntityTrackerRegistry registry = tracker.registry();
        List<PlayerChannelHandler> viewers = registry.viewedPlayer().filter(handler -> tracker.isSpawned(handler.uuid())).toList();
        for (PlayerChannelHandler viewer : viewers) {
            registry.remove(viewer.player());
            registry.spawn(viewer.player());
        }
        registry.save();
    }
}
