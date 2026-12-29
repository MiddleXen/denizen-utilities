package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.google.common.collect.MapMaker;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.mount.MountController;
import kr.toxicity.model.api.mount.MountControllers;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.platform.PlatformLivingEntity;
import kr.toxicity.model.api.platform.PlatformPlayer;
import kr.toxicity.model.api.tracker.Tracker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;
import java.util.Set;

public final class SeatController implements MountController {

    private static final Set<String> KEYS = Set.of("type", "speed", "can_dismount", "can_jump", "can_be_damaged_by_rider");
    private static final Map<RenderedBone, SeatController> CONTROLLERS = new MapMaker().weakKeys().makeMap();

    private final MountController source;
    private final float speed;
    private final boolean canDismount;
    private final boolean canJump;
    private final boolean canBeDamagedByRider;

    private SeatController(MountController source, float speed, boolean canDismount, boolean canJump, boolean canBeDamagedByRider) {
        this.source = source;
        this.speed = speed;
        this.canDismount = canDismount;
        this.canJump = canJump;
        this.canBeDamagedByRider = canBeDamagedByRider;
    }

    public static @Nullable SeatController parse(@NotNull MapTag input) {
        MountController source = switch (CoreUtilities.toLowerCase(input.getElement("type", "walk").asString())) {
            case "walk" -> MountControllers.WALK;
            case "fly" -> MountControllers.FLY;
            case "none" -> MountControllers.NONE;
            case "disabled" -> MountControllers.INVALID;
            default -> null;
        };
        ElementTag speed = input.getElement("speed", "1");
        if (source == null || !speed.isFloat() || !KEYS.containsAll(input.entrySet().stream().map(entry -> entry.getKey().low).toList())) {
            return null;
        }
        return new SeatController(source, speed.asFloat(),
                input.getElement("can_dismount", "true").asBoolean(),
                input.getElement("can_jump", "true").asBoolean(),
                input.getElement("can_be_damaged_by_rider", "false").asBoolean());
    }

    public static @NotNull MapTag describe(@NotNull MountController controller) {
        MapTag map = new MapTag();
        map.putObject("type", new ElementTag(!controller.canMount() ? "disabled" : !controller.canControl() ? "none" : controller.canFly() ? "fly" : "walk"));
        map.putObject("speed", new ElementTag(controller instanceof SeatController seat ? seat.speed : 1));
        map.putObject("can_dismount", new ElementTag(controller.canDismountBySelf()));
        map.putObject("can_jump", new ElementTag(controller.canJump()));
        map.putObject("can_be_damaged_by_rider", new ElementTag(controller.canBeDamagedByRider()));
        return map;
    }

    public void apply(@NotNull Tracker tracker, @NotNull RenderedBone bone) {
        CONTROLLERS.put(bone, this);
        HitBox hitBox = bone.getHitBox();
        if (hitBox != null) {
            hitBox.mountController(this);
        }
        if (!ModelValues.isSet(tracker, "seats")) {
            ModelValues.set(tracker, "seats", new ElementTag(true));
            tracker.listenHitBox((created, listener) -> listener.create(target -> {
                SeatController controller = CONTROLLERS.get(created);
                if (controller != null) {
                    target.mountController(controller);
                }
            }));
        }
    }

    @Override
    public @NotNull Vector3f move(@NotNull PlatformPlayer player, @NotNull PlatformLivingEntity entity, @NotNull Vector3f input, @NotNull Vector3f travelVector) {
        return source.move(player, entity, input, travelVector).mul(speed);
    }

    @Override
    public boolean canMount() {
        return source.canMount();
    }

    @Override
    public boolean canControl() {
        return source.canControl();
    }

    @Override
    public boolean canFly() {
        return source.canFly();
    }

    @Override
    public boolean canJump() {
        return canJump;
    }

    @Override
    public boolean canDismountBySelf() {
        return canDismount;
    }

    @Override
    public boolean canBeDamagedByRider() {
        return canBeDamagedByRider;
    }
}
