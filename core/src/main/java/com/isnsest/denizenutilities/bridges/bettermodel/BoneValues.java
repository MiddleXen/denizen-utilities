package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.google.common.collect.MapMaker;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.nms.ModelDisplay;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BoneValues {

    private static final Map<RenderedBone, Map<String, ObjectTag>> VALUES = new MapMaker().weakKeys().makeMap();

    private BoneValues() {}

    public static @Nullable ObjectTag get(@NotNull RenderedBone bone, @NotNull String name) {
        Map<String, ObjectTag> values = VALUES.get(bone);
        return values == null ? null : values.get(name);
    }

    public static void update(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull TrackerUpdateAction action, @NotNull String name, @NotNull ObjectTag value) {
        set(tracker, predicate, name, value);
        update(tracker, predicate, action);
    }

    public static void update(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull TrackerUpdateAction action) {
        if (tracker.tryUpdate(action, predicate)) {
            tracker.tryUpdate((bone, matcher) -> {
                if (matcher.test(bone)) {
                    keepHidden(bone);
                }
                return false;
            }, predicate);
            tracker.forceUpdate(true);
        }
    }

    public static void setItem(@NotNull RenderedBone bone, @NotNull TransformedItemStack item) {
        bone.itemStack(_ -> true, item);
        keepHidden(bone);
    }

    public static void keepHidden(@NotNull RenderedBone bone) {
        ModelDisplay display = bone.getDisplay();
        if (display != null && get(bone, "visible") instanceof ElementTag visible && !visible.asBoolean()) {
            display.invisible(true);
        }
    }

    public static void set(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull String name, @NotNull ObjectTag value) {
        tracker.tryUpdate((bone, matcher) -> {
            if (matcher.test(bone)) {
                VALUES.computeIfAbsent(bone, _ -> new ConcurrentHashMap<>()).put(name, value);
            }
            return false;
        }, predicate);
    }
}
