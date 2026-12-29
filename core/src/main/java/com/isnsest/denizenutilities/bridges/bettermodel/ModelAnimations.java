package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.core.ElementTag;
import com.google.common.collect.MapMaker;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.bettermodel.events.BMAnimationEndsScriptEvent;
import com.isnsest.denizenutilities.bridges.bettermodel.events.BMAnimationStartsScriptEvent;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.animation.AnimationOverrideState;
import kr.toxicity.model.api.animation.AnimationStateHandler;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.blueprint.BlueprintAnimation;
import kr.toxicity.model.api.script.BlueprintScript;
import kr.toxicity.model.api.script.TimeScript;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

public final class ModelAnimations implements Listener {

    private static final long UNSEEN_CHECK_TICKS = 20L;
    private static final int SCRIPT_TICKS = scriptTicks();

    private static final Map<Tracker, List<Playback>> PLAYING = new IdentityHashMap<>();
    private static final Map<Tracker, List<ScriptRun>> SCRIPTS = new MapMaker().weakKeys().makeMap();

    private static final class Playback {
        private final Tracker tracker;
        private final String animation;
        private final Set<String> bones;
        private final Player player;
        private final boolean limb;
        private volatile boolean interrupted;

        private Playback(Tracker tracker, String animation, Set<String> bones, Player player, boolean limb) {
            this.tracker = tracker;
            this.animation = animation;
            this.bones = bones;
            this.player = player;
            this.limb = limb;
        }

        private boolean isCoveredBy(String animation, Set<String> bones, Player player) {
            if (!this.animation.equals(animation) || bones != null && (this.bones == null || !bones.containsAll(this.bones))) {
                return false;
            }
            return this.player == null ? player == null : player != null && this.player.getUniqueId().equals(player.getUniqueId());
        }
    }

    private static final class ScriptRun {
        private final Playback playback;
        private final AnimationStateHandler<TimeScript> scripts;
        private volatile boolean finished;

        private ScriptRun(Playback playback, AnimationStateHandler<TimeScript> scripts) {
            this.playback = playback;
            this.scripts = scripts;
        }
    }

    private ModelAnimations() {}

    public static void register() {
        Bukkit.getPluginManager().registerEvents(new ModelAnimations(), DenizenUtilities.getInstance());
        Bukkit.getScheduler().runTaskTimer(DenizenUtilities.getInstance(), ModelAnimations::tickScripts, 1L, 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        List<Playback> personal = new ArrayList<>();
        synchronized (PLAYING) {
            for (List<Playback> playing : PLAYING.values()) {
                for (Playback playback : playing) {
                    if (!playback.limb && playback.player != null && playback.player.getUniqueId().equals(event.getPlayer().getUniqueId())) {
                        playback.interrupted = true;
                        personal.add(playback);
                    }
                }
            }
        }
        personal.forEach(playback -> finish(playback, "removed"));
    }

    public static boolean play(@NotNull Tracker tracker, @NotNull BlueprintAnimation animation, @NotNull AnimationModifier modifier, @Nullable Set<String> bones, @Nullable Player player) {
        Playback playback = new Playback(tracker, animation.name(), bones, player, false);
        AnimationModifier personal = player == null ? modifier : modifier.toBuilder().player(BukkitAdapter.adapt(player)).build();
        Runnable end = () -> finish(playback, "finished");
        List<Playback> replaced = begin(playback);
        boolean started;
        if (bones == null) {
            started = tracker.animate(animation, personal, end);
        } else {
            started = tracker.getPipeline().matchAnimation((bone, _) ->
                    bones.contains(bone.name().name()) && bone.addAnimation(AnimationOverrideState.MATCHED, animation, personal, end));
            if (started) {
                playScripts(playback, animation, personal);
            }
        }
        replaced.forEach(old -> BMAnimationEndsScriptEvent.fire(tracker, old.animation, old.player, "replaced"));
        if (started) {
            BMAnimationStartsScriptEvent.fire(tracker, playback.animation, player);
            if (personal.type(animation.loop()) == AnimationIterator.Type.PLAY_ONCE) {
                finishUnseen(playback, Math.round(animation.length() * 20 / Math.max(personal.speedValue(), 0.01f)) + personal.start() + personal.end() + 1L);
            }
        } else {
            forget(playback);
        }
        return started;
    }

    public static @NotNull List<String> running(@NotNull Tracker tracker) {
        synchronized (PLAYING) {
            return PLAYING.getOrDefault(tracker, List.of()).stream()
                    .filter(playback -> playback.player == null || playback.limb)
                    .map(playback -> playback.animation)
                    .toList();
        }
    }

    public static boolean isPaused(@NotNull Tracker tracker) {
        return ModelValues.isSet(tracker, "paused");
    }

    public static void setPaused(@NotNull Tracker tracker, boolean paused) {
        tracker.pause(paused);
        ModelValues.set(tracker, "paused", paused ? new ElementTag(true) : null);
    }

    public static void limbStarted(@NotNull Tracker tracker, @NotNull String animation, @NotNull Player player) {
        Playback playback = new Playback(tracker, animation, null, player, true);
        begin(playback).forEach(old -> BMAnimationEndsScriptEvent.fire(tracker, old.animation, old.player, "replaced"));
        BMAnimationStartsScriptEvent.fire(tracker, animation, player);
    }

    public static boolean stop(@NotNull Tracker tracker, @NotNull Predicate<RenderedBone> filter, @NotNull String animation, @Nullable Set<String> bones, @Nullable Player player) {
        boolean stopped = tracker.stopAnimation(filter, animation, player == null ? null : BukkitAdapter.adapt(player));
        List<Playback> ended = new ArrayList<>();
        synchronized (PLAYING) {
            for (Playback playback : PLAYING.getOrDefault(tracker, List.of())) {
                if (playback.isCoveredBy(animation, bones, player)) {
                    playback.interrupted = true;
                    ended.add(playback);
                }
            }
        }
        ended.forEach(playback -> finish(playback, "stopped"));
        return stopped;
    }

    private static List<Playback> begin(Playback playback) {
        List<Playback> replaced = new ArrayList<>();
        boolean known;
        synchronized (PLAYING) {
            known = PLAYING.containsKey(playback.tracker);
            List<Playback> playing = PLAYING.computeIfAbsent(playback.tracker, _ -> new ArrayList<>());
            playing.removeIf(old -> old.isCoveredBy(playback.animation, playback.bones, playback.player) && replaced.add(old));
            playing.add(playback);
        }
        replaced.forEach(old -> old.interrupted = true);
        if (!known) {
            BetterModelUtils.onClose(playback.tracker, ModelAnimations::closed);
        }
        return replaced;
    }

    private static boolean forget(Playback playback) {
        synchronized (PLAYING) {
            List<Playback> playing = PLAYING.get(playback.tracker);
            return playing != null && playing.remove(playback);
        }
    }

    private static boolean isPlaying(Playback playback) {
        synchronized (PLAYING) {
            return PLAYING.getOrDefault(playback.tracker, List.of()).contains(playback);
        }
    }

    private static void finish(Playback playback, String reason) {
        if (forget(playback)) {
            BMAnimationEndsScriptEvent.fire(playback.tracker, playback.animation, playback.player, reason);
        }
    }

    private static void finishUnseen(Playback playback, long delay) {
        Bukkit.getScheduler().runTaskLater(DenizenUtilities.getInstance(), () -> {
            if (!isPlaying(playback)) {
                return;
            }
            if (!isPaused(playback.tracker) && isUnseen(playback)) {
                playback.interrupted = true;
                finish(playback, "finished");
            } else {
                finishUnseen(playback, UNSEEN_CHECK_TICKS);
            }
        }, delay);
    }

    private static boolean isUnseen(Playback playback) {
        if (playback.player == null) {
            return playback.tracker.playerCount() == 0;
        }
        UUID viewer = playback.player.getUniqueId();
        return playback.tracker.getPipeline().viewedPlayer().noneMatch(handler -> handler.uuid().equals(viewer));
    }

    private static void closed(Tracker tracker) {
        List<Playback> playing;
        synchronized (PLAYING) {
            playing = PLAYING.remove(tracker);
        }
        SCRIPTS.remove(tracker);
        if (playing != null) {
            for (Playback playback : playing) {
                playback.interrupted = true;
                BMAnimationEndsScriptEvent.fire(tracker, playback.animation, playback.player, playback.limb ? "finished" : "removed");
            }
        }
    }

    private static void playScripts(Playback playback, BlueprintAnimation animation, AnimationModifier modifier) {
        BlueprintScript script = animation.script(modifier);
        if (script == null) {
            return;
        }
        Tracker tracker = playback.tracker;
        AnimationStateHandler<TimeScript> scripts = new AnimationStateHandler<>(TimeScript.EMPTY, (reached, _) -> {
            if (reached != null) {
                reached.accept(tracker);
            }
        });
        ScriptRun run = new ScriptRun(playback, scripts);
        scripts.addAnimation(playback.animation, script.iterator(modifier), modifier, () -> run.finished = true);
        SCRIPTS.computeIfAbsent(tracker, _ -> new CopyOnWriteArrayList<>()).add(run);
    }

    private static void tickScripts() {
        for (Map.Entry<Tracker, List<ScriptRun>> entry : SCRIPTS.entrySet()) {
            Tracker tracker = entry.getKey();
            if (isPaused(tracker) || tracker.playerCount() == 0) {
                continue;
            }
            List<ScriptRun> running = entry.getValue();
            for (ScriptRun run : running) {
                for (int tick = 0; tick < SCRIPT_TICKS && !run.finished && !run.playback.interrupted; tick++) {
                    run.scripts.tick();
                }
            }
            running.removeIf(run -> run.finished || run.playback.interrupted);
        }
    }

    private static int scriptTicks() {
        try {
            return Math.max(1, 50 / Tracker.class.getField("TRACKER_TICK_INTERVAL").getInt(null));
        } catch (ReflectiveOperationException e) {
            return 1;
        }
    }
}
