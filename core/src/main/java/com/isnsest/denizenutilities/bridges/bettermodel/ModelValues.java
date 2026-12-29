package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.ObjectTag;
import com.google.common.collect.MapMaker;
import kr.toxicity.model.api.tracker.Tracker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ModelValues {

    private static final Map<Tracker, Map<String, ObjectTag>> VALUES = new MapMaker().weakKeys().makeMap();

    private ModelValues() {}

    public static @Nullable ObjectTag get(@NotNull Tracker tracker, @NotNull String name) {
        Map<String, ObjectTag> values = VALUES.get(tracker);
        return values == null ? null : values.get(name);
    }

    public static boolean isSet(@NotNull Tracker tracker, @NotNull String name) {
        return get(tracker, name) != null;
    }

    public static void set(@NotNull Tracker tracker, @NotNull String name, @Nullable ObjectTag value) {
        if (value != null) {
            VALUES.computeIfAbsent(tracker, _ -> new ConcurrentHashMap<>()).put(name, value);
            return;
        }
        Map<String, ObjectTag> values = VALUES.get(tracker);
        if (values != null) {
            values.remove(name);
        }
    }
}
