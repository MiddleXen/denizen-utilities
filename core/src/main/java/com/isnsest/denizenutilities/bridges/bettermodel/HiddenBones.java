package com.isnsest.denizenutilities.bridges.bettermodel;

import com.google.common.collect.MapMaker;
import com.isnsest.denizenutilities.DenizenUtilities;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.event.ModelSpawnAtPlayerEvent;
import kr.toxicity.model.api.nms.PacketBundler;
import kr.toxicity.model.api.platform.PlatformPlayer;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HiddenBones {

    private static final long SPAWN_RECHECK_TICKS = 2L;

    private static final Map<Tracker, Map<UUID, Set<RenderedBone>>> HIDDEN = new MapMaker().weakKeys().makeMap();

    private HiddenBones() {}

    public static void register() {
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), ModelSpawnAtPlayerEvent.class, event -> {
            Tracker tracker = event.getTracker();
            PlatformPlayer player = event.getPlayer();
            if (hiddenFrom(tracker, player).isEmpty()) {
                return;
            }
            Runnable hide = () -> remove(tracker, player, hiddenFrom(tracker, player));
            tracker.task(hide);
            Bukkit.getScheduler().runTaskLater(DenizenUtilities.getInstance(), () -> tracker.task(hide), SPAWN_RECHECK_TICKS);
        });
    }

    public static void hide(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull PlatformPlayer player) {
        List<RenderedBone> bones = select(tracker, predicate);
        HIDDEN.computeIfAbsent(tracker, _ -> new ConcurrentHashMap<>()).computeIfAbsent(player.uuid(), _ -> ConcurrentHashMap.newKeySet()).addAll(bones);
        tracker.task(() -> remove(tracker, player, bones));
    }

    public static void show(@NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull PlatformPlayer player) {
        Set<RenderedBone> hidden = HIDDEN.getOrDefault(tracker, Map.of()).get(player.uuid());
        if (hidden == null) {
            return;
        }
        List<RenderedBone> bones = select(tracker, predicate).stream().filter(hidden::remove).toList();
        if (bones.isEmpty()) {
            return;
        }
        tracker.task(() -> {
            if (!tracker.isSpawned(player.uuid())) {
                return;
            }
            PacketBundler bundler = BetterModel.nms().createBundler(bones.size() * 3 + 1);
            bones.forEach(bone -> bone.spawn(false, bundler));
            if (tracker instanceof EntityTracker entityTracker) {
                BetterModel.nms().mount(entityTracker.registry(), bundler);
            }
            bundler.send(player);
        });
    }

    private static Set<RenderedBone> hiddenFrom(Tracker tracker, PlatformPlayer player) {
        return HIDDEN.getOrDefault(tracker, Map.of()).getOrDefault(player.uuid(), Set.of());
    }

    private static List<RenderedBone> select(Tracker tracker, BonePredicate predicate) {
        List<RenderedBone> bones = new ArrayList<>();
        tracker.tryUpdate((bone, matcher) -> {
            if (matcher.test(bone) && bone.getDisplay() != null) {
                bones.add(bone);
            }
            return false;
        }, predicate);
        return bones;
    }

    private static void remove(Tracker tracker, PlatformPlayer player, Iterable<RenderedBone> bones) {
        if (!tracker.isSpawned(player.uuid())) {
            return;
        }
        PacketBundler bundler = BetterModel.nms().createBundler(8);
        bones.forEach(bone -> bone.getDisplay().remove(bundler));
        if (bundler.isNotEmpty()) {
            bundler.send(player);
        }
    }
}
