package com.isnsest.denizenutilities.bridges.bettermodel;

import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.bettermodel.events.BMModelDismountedScriptEvent;
import com.isnsest.denizenutilities.bridges.bettermodel.events.BMModelMountedScriptEvent;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitEntity;
import kr.toxicity.model.api.event.DismountModelEvent;
import kr.toxicity.model.api.event.MountModelEvent;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModelRiders {

    private static final int RESTORE_DELAY_TICKS = 2;

    private static final Map<UUID, Ride> RIDES = new ConcurrentHashMap<>();
    private static final Map<UUID, RiddenMob> MOBS = new ConcurrentHashMap<>();

    private record Ride(Tracker tracker, RenderedBone seat, HitBox hitBox, PlatformEntity passenger) {
        private boolean isOn(UUID mob) {
            return hitBox.source().uuid().equals(mob);
        }

        private boolean isOver() {
            return !(passenger instanceof BukkitEntity entity) || !(entity.source().getVehicle() instanceof HitBox vehicle) || !isOn(vehicle.source().uuid());
        }

        private boolean isDriven() {
            return passenger instanceof BukkitEntity entity && entity.source() instanceof Player && hitBox.mountController().canControl();
        }
    }

    private static final class RiddenMob {
        private final boolean hadAI;
        private int idleTicks;

        private RiddenMob(boolean hadAI) {
            this.hadAI = hadAI;
        }
    }

    private ModelRiders() {}

    public static void register() {
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), MountModelEvent.class, event -> mounted(event.tracker(), event.bone(), event.hitbox(), event.entity()));
        BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), DismountModelEvent.class, event -> dismounted(event.entity()));
        Bukkit.getScheduler().runTaskTimer(DenizenUtilities.getInstance(), ModelRiders::tick, 1L, 1L);
    }

    static void mounted(@NotNull Tracker tracker, @NotNull RenderedBone seat, @NotNull HitBox hitBox, @NotNull PlatformEntity passenger) {
        dismounted(passenger);
        RIDES.put(passenger.uuid(), new Ride(tracker, seat, hitBox, passenger));
        if (hitBox.mountController().canControl() && Bukkit.getEntity(hitBox.source().uuid()) instanceof Mob mob) {
            MOBS.computeIfAbsent(mob.getUniqueId(), _ -> new RiddenMob(mob.hasAI())).idleTicks = 0;
        }
        BMModelMountedScriptEvent.instance.mounted(tracker, seat, hitBox, passenger);
    }

    static void dismounted(@NotNull PlatformEntity passenger) {
        Ride ride = RIDES.remove(passenger.uuid());
        if (ride != null) {
            BMModelDismountedScriptEvent.instance.dismounted(ride.tracker(), ride.seat(), ride.passenger());
        }
    }

    private static void tick() {
        for (Ride ride : RIDES.values()) {
            if (ride.isOver()) {
                dismounted(ride.passenger());
            }
        }
        MOBS.entrySet().removeIf(entry -> update(entry.getKey(), entry.getValue()));
    }

    private static boolean update(UUID id, RiddenMob state) {
        if (!(Bukkit.getEntity(id) instanceof Mob mob)) {
            return true;
        }
        boolean ridden = false;
        for (Ride ride : RIDES.values()) {
            if (ride.isOn(id)) {
                ridden = true;
                if (ride.isDriven()) {
                    state.idleTicks = 0;
                    return false;
                }
            }
        }
        if (++state.idleTicks == RESTORE_DELAY_TICKS) {
            mob.setAI(state.hadAI);
        }
        return !ridden && state.idleTicks >= RESTORE_DELAY_TICKS;
    }
}
