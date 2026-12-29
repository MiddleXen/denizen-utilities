package com.isnsest.denizenutilities.bridges.bettermodel;

import com.google.common.collect.MapMaker;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class BoneRotations {

    private static final Map<RenderedBone, AtomicReference<Quaternionf>> LOCAL = new MapMaker().weakKeys().makeMap();
    private static final Map<RenderedBone, AtomicReference<Quaternionf>> GLOBAL = new MapMaker().weakKeys().makeMap();

    private BoneRotations() {}

    public static void setLocal(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull Quaternionf rotation) {
        set(tracker, predicate, rotation, false);
    }

    public static void setGlobal(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull Quaternionf rotation) {
        set(tracker, predicate, rotation, true);
    }

    private static void set(Tracker tracker, BonePredicate predicate, Quaternionf rotation, boolean global) {
        tracker.tryUpdate((bone, matcher) -> {
            if (matcher.test(bone)) {
                (global ? GLOBAL : LOCAL).computeIfAbsent(bone, target -> register(target, global)).set(rotation);
            }
            return false;
        }, predicate);
    }

    private static AtomicReference<Quaternionf> register(RenderedBone bone, boolean global) {
        AtomicReference<Quaternionf> current = new AtomicReference<>(new Quaternionf());
        if (global) {
            bone.addGlobalRotModifier(_ -> true, rotation -> rotation.set(current.get()));
        } else {
            bone.addLocalRotModifier(_ -> true, rotation -> rotation.set(current.get()));
        }
        return current;
    }
}
