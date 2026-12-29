package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.tags.TagContext;
import com.denizenscript.denizencore.utilities.text.StringHolder;
import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.BoneTags;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.bukkit.platform.BukkitLocation;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.entity.BaseEntity;
import kr.toxicity.model.api.event.PluginEndReloadEvent;
import kr.toxicity.model.api.event.PluginStartReloadEvent;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SummonedModels implements Listener {

    private static final long UPDATE_PERIOD_TICKS = 10L;
    private static final int SAVE_PERIOD_TICKS = 100;
    private static final BonePredicate HITBOX_BONES = hitboxBones();

    private static final Map<UUID, Summoned> MODELS = new ConcurrentHashMap<>();
    private static final Map<UUID, Saved> SAVED = new ConcurrentHashMap<>();
    private static volatile boolean reloading;
    private static volatile boolean changed;
    private static volatile boolean unloading;
    private static int lastWrite;
    private static boolean recreating;

    private static final class Summoned {
        private final Setup setup;
        private final Set<UUID> viewers = new HashSet<>();
        private volatile DummyTracker tracker;
        private volatile Entity carrier;

        private Summoned(DummyTracker tracker, Setup setup) {
            this.tracker = tracker;
            this.setup = setup;
        }
    }

    public record Setup(@NotNull MapTag mechanisms, @NotNull TagContext context, boolean hitboxes, boolean persistent) {}

    record Saved(String model, String world, Vector position, float yaw, float pitch, Setup setup) {}

    private SummonedModels() {}

    public static void register() {
        Bukkit.getPluginManager().registerEvents(new SummonedModels(), DenizenUtilities.getInstance());
        SAVED.putAll(SummonedModelStorage.load());
        Bukkit.getScheduler().runTaskTimer(DenizenUtilities.getInstance(), SummonedModels::updateAll, 1L, UPDATE_PERIOD_TICKS);
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), PluginStartReloadEvent.class, _ -> reloading = true);
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), PluginEndReloadEvent.class, _ -> {
            reloading = false;
            MainThread.run(SummonedModels::recreateAll);
        });
    }

    static boolean isReloading() {
        return Bukkit.isPrimaryThread() ? recreating : reloading;
    }

    public static @NotNull DummyTracker summon(@NotNull ModelRenderer renderer, @NotNull Location location, @NotNull Setup setup) {
        return summon(UUID.randomUUID(), renderer, location, setup);
    }

    private static DummyTracker summon(UUID id, ModelRenderer renderer, Location location, Setup setup) {
        Summoned model = new Summoned(renderer.create(BukkitAdapter.adapt(location)), setup);
        track(id, model);
        configure(model);
        save(id, model);
        update(model);
        return model.tracker;
    }

    private static void configure(Summoned model) {
        if (model.setup.hitboxes()) {
            listenSeats(model.tracker);
        }
        BMActiveModelTag activeModel = new BMActiveModelTag(model.tracker);
        for (Map.Entry<StringHolder, ObjectTag> entry : model.setup.mechanisms().entrySet()) {
            activeModel.adjust(new Mechanism(entry.getKey().str, entry.getValue(), model.setup.context()));
        }
    }

    public static @Nullable DummyTracker get(@NotNull UUID id) {
        Summoned model = MODELS.get(id);
        return model == null ? null : model.tracker;
    }

    public static @NotNull UUID idOf(@NotNull DummyTracker tracker) {
        for (Map.Entry<UUID, Summoned> entry : MODELS.entrySet()) {
            if (entry.getValue().tracker == tracker) {
                return entry.getKey();
            }
        }
        UUID id = UUID.randomUUID();
        if (!tracker.isClosed()) {
            track(id, new Summoned(tracker, null));
        }
        return id;
    }

    static @Nullable Tracker ownerOf(@NotNull HitBox hitBox) {
        UUID source = hitBox.source().uuid();
        for (Summoned model : MODELS.values()) {
            Entity carrier = model.carrier;
            if (carrier != null && carrier.getUniqueId().equals(source)) {
                return model.tracker;
            }
        }
        return null;
    }

    public static @NotNull Location locationOf(@NotNull Tracker tracker) {
        return ((BukkitLocation) tracker.location()).source().clone();
    }

    public static void teleport(@NotNull DummyTracker tracker, @NotNull Location location) {
        World previous = locationOf(tracker).getWorld();
        tracker.location(BukkitAdapter.adapt(location.clone()));
        MODELS.forEach((id, model) -> {
            if (model.tracker != tracker || model.setup == null) {
                return;
            }
            if (previous != location.getWorld()) {
                removeViewers(model);
                removeHitboxes(model);
            } else if (model.carrier != null) {
                if (location.isChunkLoaded()) {
                    model.carrier.teleport(location);
                } else {
                    removeHitboxes(model);
                }
            }
            save(id, model);
            update(model);
        });
    }

    private static void track(UUID id, Summoned model) {
        MODELS.put(id, model);
        onClose(id, model);
    }

    private static void onClose(UUID id, Summoned model) {
        BetterModelUtils.onClose(model.tracker, closed -> {
            if (model.tracker == closed && !(recreating && Bukkit.isPrimaryThread())) {
                MODELS.remove(id, model);
                if (!isShuttingDown()) {
                    MainThread.run(() -> removeHitboxes(model));
                    forget(id, model);
                }
            }
        });
    }

    private static boolean isShuttingDown() {
        return Bukkit.isStopping() || !Bukkit.getPluginManager().isPluginEnabled("BetterModel");
    }

    private static void save(UUID id, Summoned model) {
        if (model.setup == null || !model.setup.persistent()) {
            return;
        }
        Location location = locationOf(model.tracker);
        SAVED.put(id, new Saved(model.tracker.name(), location.getWorld().getName(), location.toVector(), location.getYaw(), location.getPitch(), model.setup));
        changed = true;
    }

    private static void forget(UUID id, Summoned model) {
        if (!unloading && model.setup != null && model.setup.persistent() && SAVED.remove(id) != null) {
            changed = true;
        }
    }

    private static void writeChanges(boolean now) {
        if (changed) {
            changed = false;
            SummonedModelStorage.save(SAVED, now);
        }
    }

    private static void restoreSaved() {
        if (reloading) {
            return;
        }
        SAVED.forEach((id, saved) -> {
            if (MODELS.containsKey(id)) {
                return;
            }
            World world = Bukkit.getWorld(saved.world());
            ModelRenderer renderer = world == null ? null : BetterModel.modelOrNull(saved.model());
            if (renderer != null) {
                summon(id, renderer, saved.position().toLocation(world, saved.yaw(), saved.pitch()), saved.setup());
            }
        });
    }

    private static void listenSeats(Tracker tracker) {
        tracker.listenHitBox((bone, listener) -> listener
                .mount((hitBox, entity) -> ModelRiders.mounted(tracker, bone, hitBox, entity))
                .dismount((_, entity) -> ModelRiders.dismounted(entity)));
    }

    private static void updateHitboxes(Summoned model, Location location) {
        if (!model.setup.hitboxes() || model.tracker.isClosed() || !location.isChunkLoaded() || !location.getChunk().isEntitiesLoaded() || hasHitboxes(model)) {
            return;
        }
        removeHitboxes(model);
        Entity carrier = location.getWorld().spawn(location, Marker.class, marker -> marker.setPersistent(false));
        model.carrier = carrier;
        model.tracker.createHitBox(BaseEntity.of(BukkitAdapter.adapt(carrier)), null, HITBOX_BONES);
    }

    public static boolean hasHitboxBones(@NotNull Tracker tracker) {
        return tracker.tryUpdate((bone, matcher) -> matcher.test(bone), HITBOX_BONES);
    }

    private static boolean hasHitboxes(Summoned model) {
        if (model.carrier == null) {
            return false;
        }
        for (RenderedBone bone : model.tracker.bones()) {
            HitBox hitBox = bone.getHitBox();
            if (hitBox != null && !(hitBox instanceof Entity entity ? entity.isValid() : Bukkit.getEntity(hitBox.uuid()) != null)) {
                return false;
            }
        }
        return true;
    }

    private static void removeHitboxes(Summoned model) {
        if (model.carrier == null) {
            return;
        }
        Entity carrier = model.carrier;
        model.carrier = null;
        for (RenderedBone bone : model.tracker.bones()) {
            HitBox hitBox = bone.getHitBox();
            if (hitBox != null) {
                hitBox.dismountAll();
                hitBox.removeHitBox();
            }
        }
        carrier.remove();
    }

    private static BonePredicate hitboxBones() {
        try {
            Field field = EntityTracker.class.getDeclaredField("CREATE_HITBOX_PREDICATE");
            field.setAccessible(true);
            return (BonePredicate) field.get(null);
        } catch (ReflectiveOperationException e) {
            return BonePredicate.from(bone -> bone.getGroup().getMountController().canMount() || bone.name().tagged(BoneTags.HITBOX) || bone.name().name().equals("hitbox"));
        }
    }

    private static void updateAll() {
        restoreSaved();
        if (Bukkit.getCurrentTick() - lastWrite >= SAVE_PERIOD_TICKS) {
            lastWrite = Bukkit.getCurrentTick();
            writeChanges(false);
        }
        for (Summoned model : MODELS.values()) {
            if (model.setup != null) {
                update(model);
            }
        }
    }

    private static void update(Summoned model) {
        Location location = locationOf(model.tracker);
        updateHitboxes(model, location);
        World world = location.getWorld();
        long chunk = Chunk.getChunkKey(location);
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            boolean visible = player.getWorld() == world && player.isChunkSent(chunk);
            if (visible == model.viewers.contains(uuid)) {
                continue;
            }
            if (!visible) {
                removeViewer(model, player);
            } else if (BetterModel.player(uuid).isPresent()) {
                model.viewers.add(uuid);
                model.tracker.spawn(BukkitAdapter.adapt(player));
            }
        }
    }

    private static void removeViewer(Summoned model, Player player) {
        if (model.viewers.remove(player.getUniqueId()) && model.tracker.isSpawned(player.getUniqueId())) {
            model.tracker.remove(BukkitAdapter.adapt(player));
        }
    }

    private static void removeViewers(Summoned model) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeViewer(model, player);
        }
        model.viewers.clear();
    }

    private static void recreateAll() {
        recreating = true;
        try {
            MODELS.forEach(SummonedModels::recreate);
        } finally {
            recreating = false;
        }
    }

    private static void recreate(UUID id, Summoned model) {
        DummyTracker previous = model.tracker;
        if (model.setup == null) {
            return;
        }
        ModelRenderer renderer = BetterModel.modelOrNull(previous.name());
        if (renderer == previous.renderer()) {
            return;
        }
        removeHitboxes(model);
        previous.close();
        if (renderer == null) {
            MODELS.remove(id, model);
            return;
        }
        model.tracker = renderer.create(previous.location());
        onClose(id, model);
        configure(model);
        model.tracker.scaler(previous.scaler());
        model.viewers.clear();
        update(model);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        MODELS.values().forEach(model -> removeViewer(model, event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangeWorld(PlayerChangedWorldEvent event) {
        MODELS.values().forEach(model -> removeViewer(model, event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        MODELS.values().forEach(model -> removeViewer(model, event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent event) {
        unloading = true;
        try {
            for (Summoned model : MODELS.values()) {
                if (locationOf(model.tracker).getWorld() == event.getWorld()) {
                    model.tracker.close();
                }
            }
        } finally {
            unloading = false;
        }
    }

    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        if (event.getPlugin() == DenizenUtilities.getInstance()) {
            writeChanges(true);
        }
    }
}
