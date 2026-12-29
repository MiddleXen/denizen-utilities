package com.isnsest.denizenutilities.bridges.bettermodel.objects;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizen.objects.ItemTag;
import com.denizenscript.denizen.objects.LocationTag;
import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizencore.objects.Adjustable;
import com.denizenscript.denizencore.objects.Fetchable;
import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.*;
import com.denizenscript.denizencore.tags.Attribute;
import com.denizenscript.denizencore.tags.ObjectTagProcessor;
import com.denizenscript.denizencore.tags.TagContext;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.isnsest.denizenutilities.Compatibility;
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.bridges.bettermodel.BoneRotations;
import com.isnsest.denizenutilities.bridges.bettermodel.BoneValues;
import com.isnsest.denizenutilities.bridges.bettermodel.HiddenBones;
import com.isnsest.denizenutilities.bridges.bettermodel.SeatController;
import com.isnsest.denizenutilities.util.DenizenM;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.bukkit.platform.BukkitItemStack;
import kr.toxicity.model.api.bukkit.platform.BukkitLocation;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.nms.ModelDisplay;
import kr.toxicity.model.api.nms.ModelNametag;
import kr.toxicity.model.api.platform.PlatformBillboard;
import kr.toxicity.model.api.platform.PlatformPlayer;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.ModelRotation;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils.changeSkin;

// <--[ObjectType]
// @name BMBoneTag
// @prefix bmbone
// @base ElementTag
// @ExampleTagBase player.model[steve].bone[head]
// @format
// The identity format for BMBoneTag is the UUID of the entity, the active model tracker name, and the bone name, separated by slashes.
// For example: 'bmbone@01234567-89ab-cdef-0123-456789abcdef/my_model/head'.
// For models summoned with <@link command bmsummon>, a unique ID is used in place of the entity UUID.
//
// @plugin denizen-utilities, BetterModel
// @description
// A BMBoneTag represents a specific bone within an active BetterModel tracker.
// This object allows manipulating rendering properties (glow, billboard, visibility),
// changing displayed items, and managing passengers if the bone is marked as a seat.
//
// -->

public class BMBoneTag implements ObjectTag, Adjustable {

    private final BMActiveModelTag model;
    private RenderedBone bone;
    private Tracker boneTracker;
    public final String name;
    private final BonePredicate bonePredicate;

    private String prefix = "bmbone";

    public BMBoneTag(EntityTracker tracker, RenderedBone bone) {
        this((Tracker) tracker, bone);
    }

    public BMBoneTag(Tracker tracker, RenderedBone bone) {
        this.model = new BMActiveModelTag(tracker);
        this.boneTracker = tracker;
        this.bone = bone;
        this.name = bone.name().name();
        this.bonePredicate = BonePredicate.name(name).withChildren();
    }

    private Tracker tracker() {
        return model.getModelTracker();
    }

    private synchronized RenderedBone bone() {
        Tracker tracker = tracker();
        if (tracker != boneTracker) {
            RenderedBone current = tracker.bone(name);
            if (current != null) {
                bone = current;
                boneTracker = tracker;
            }
        }
        return bone;
    }

    @Fetchable("bmbone")
    public static BMBoneTag valueOf(String string, TagContext context) {
        if (string == null || string.isEmpty()) return null;
        if (string.startsWith("bmbone@")) {
            string = string.substring("bmbone@".length());
        }

        List<String> parts = CoreUtilities.split(string, '/');
        if (parts.size() < 3) return null;

        try {
            UUID uuid = UUID.fromString(parts.get(0));
            String trackerName = parts.get(1);
            String boneName = parts.get(2);
            Tracker tracker = BMActiveModelTag.findTracker(uuid, trackerName);
            RenderedBone bone = tracker == null ? null : tracker.bone(boneName);
            return bone == null ? null : new BMBoneTag(tracker, bone);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean matches(String input) {
        return input != null && input.startsWith("bmbone@");
    }

    @Override
    public String getPrefix() {
        return prefix;
    }

    @Override
    public ObjectTag setPrefix(String s) {
        this.prefix = s;
        return this;
    }

    @Override
    public boolean isUnique() {
        return true;
    }

    @Override
    public String identify() {
        return "bmbone@" + model.identify().substring("bmactivemodel@".length()) + "/" + name;
    }

    @Override
    public String identifySimple() {
        return identify();
    }

    @Override
    public Object getJavaObject() {
        return bone();
    }

    @Override
    public String toString() {
        return identify();
    }

    public static final ObjectTagProcessor<BMBoneTag> tagProcessor = new ObjectTagProcessor<>();

    public static void register() {

        // <--[tag]
        // @attribute <BMBoneTag.name>
        // @returns ElementTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the name of the bone.
        // -->
        tagProcessor.registerTag(ElementTag.class, "name", (_, object) -> new ElementTag(object.name));

        // <--[tag]
        // @attribute <BMBoneTag.location>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the current world location of the bone.
        // -->
        tagProcessor.registerTag(LocationTag.class, "location", (_, object) -> {
            Vector3f relativePos = object.bone().hitBoxPosition();
            Location boneLocation = ((BukkitLocation) object.tracker().location().add(relativePos.x, relativePos.y, relativePos.z)).source();
            return new LocationTag(boneLocation);
        });

        // <--[tag]
        // @attribute <BMBoneTag.euler>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the rotation of the bone as Euler angles.
        // -->
        tagProcessor.registerTag(LocationTag.class, "euler", (_, object) -> {
            Vector3f wR = object.bone().worldRotation();
            return new LocationTag(Vector.fromJOML(wR));
        });

        // <--[tag]
        // @attribute <BMBoneTag.passengers>
        // @returns ListTag(EntityTag)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of entities mounted on this bone.
        // -->
        tagProcessor.registerTag(ListTag.class, "passengers", (_, object) -> {
            HitBox hitBox = object.bone().getHitBox();
            if (hitBox == null) {
                return new ListTag();
            }
            Entity seat = hitBox instanceof Entity entity ? entity : Bukkit.getEntity(hitBox.uuid());
            ListTag list = new ListTag();
            if (seat == null) {
                return list;
            }
            for (Entity passenger : seat.getPassengers()) {
                if (passenger instanceof HitBox) {
                    for (Entity rider : passenger.getPassengers()) {
                        list.addObject(new EntityTag(rider));
                    }
                } else {
                    list.addObject(new EntityTag(passenger));
                }
            }
            return list;
        });
        DenizenM.markTagsMainThreadOnly(tagProcessor, "passengers");

        // <--[tag]
        // @attribute <BMBoneTag.item>
        // @returns ItemTag
        // @mechanism BMBoneTag.item
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the ItemTag currently displayed on this bone.
        // -->
        tagProcessor.registerTag(ItemTag.class, "item", (_, object) -> {
            var transformed = BetterModelUtils.getTransform(object.bone()).itemStack();
            var itemStack = ((BukkitItemStack) transformed).source();
            return new ItemTag(itemStack);
        });

        // <--[tag]
        // @attribute <BMBoneTag.model>
        // @returns BMActiveModelTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the model this bone belongs to.
        // -->
        tagProcessor.registerTag(BMActiveModelTag.class, "model", (_, object) -> object.model);

        // <--[tag]
        // @attribute <BMBoneTag.parent>
        // @returns BMBoneTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the bone this bone is attached to, or null if it is a root bone.
        // -->
        tagProcessor.registerTag(BMBoneTag.class, "parent", (_, object) -> {
            RenderedBone parent = object.bone().getParent();
            return parent == null ? null : new BMBoneTag(object.tracker(), parent);
        });

        // <--[tag]
        // @attribute <BMBoneTag.is_visible>
        // @returns ElementTag(Boolean)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the bone is visible. Bones that display nothing are never visible.
        // @mechanism BMBoneTag.visible
        // -->
        tagProcessor.registerTag(ElementTag.class, "is_visible", (_, object) -> {
            ModelDisplay display = object.bone().getDisplay();
            return new ElementTag(display != null && !display.invisible());
        });

        // <--[tag]
        // @attribute <BMBoneTag.scale>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the scale of the bone's item, as a vector.
        // @mechanism BMBoneTag.scale
        // -->
        tagProcessor.registerTag(LocationTag.class, "scale", (_, object) ->
                new LocationTag(Vector.fromJOML(BetterModelUtils.getTransform(object.bone()).scale())));

        // <--[tag]
        // @attribute <BMBoneTag.translation>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the translation of the bone's item, as a vector.
        // @mechanism BMBoneTag.translation
        // -->
        tagProcessor.registerTag(LocationTag.class, "translation", (_, object) ->
                new LocationTag(Vector.fromJOML(BetterModelUtils.getTransform(object.bone()).position())));



        // <--[tag]
        // @attribute <BMBoneTag.glow>
        // @returns ElementTag(Boolean)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the bone was set to glow, on itself or with the whole model.
        // @mechanism BMBoneTag.glow
        // -->
        tagProcessor.registerTag(ElementTag.class, "glow", (_, object) -> BoneValues.get(object.bone(), "glow") instanceof ElementTag glow ? glow : new ElementTag(false));

        // <--[tag]
        // @attribute <BMBoneTag.glow_color>
        // @returns ColorTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the glow color last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.glow_color
        // -->
        tagProcessor.registerTag(ColorTag.class, "glow_color", (_, object) -> (ColorTag) BoneValues.get(object.bone(), "glow_color"));

        // <--[tag]
        // @attribute <BMBoneTag.tint>
        // @returns ColorTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the tint color last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.tint
        // -->
        tagProcessor.registerTag(ColorTag.class, "tint", (_, object) -> (ColorTag) BoneValues.get(object.bone(), "tint"));

        // <--[tag]
        // @attribute <BMBoneTag.billboard>
        // @returns ElementTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the billboard mode last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.billboard
        // -->
        tagProcessor.registerTag(ElementTag.class, "billboard", (_, object) -> (ElementTag) BoneValues.get(object.bone(), "billboard"));

        // <--[tag]
        // @attribute <BMBoneTag.view_range>
        // @returns ElementTag(Decimal)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the view range last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.view_range
        // -->
        tagProcessor.registerTag(ElementTag.class, "view_range", (_, object) -> (ElementTag) BoneValues.get(object.bone(), "view_range"));

        // <--[tag]
        // @attribute <BMBoneTag.brightness>
        // @returns MapTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the brightness override last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.brightness
        // -->
        tagProcessor.registerTag(MapTag.class, "brightness", (_, object) -> (MapTag) BoneValues.get(object.bone(), "brightness"));

        // <--[tag]
        // @attribute <BMBoneTag.shadow_radius>
        // @returns ElementTag(Decimal)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the shadow radius last set on this bone or on the whole model with the mechanism, or null if it was never set.
        // @mechanism BMBoneTag.shadow_radius
        // -->
        tagProcessor.registerTag(ElementTag.class, "shadow_radius", (_, object) -> (ElementTag) BoneValues.get(object.bone(), "shadow_radius"));

        // <--[tag]
        // @attribute <BMBoneTag.glint>
        // @returns ElementTag(Boolean)
        // @mechanism BMBoneTag.glint
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the enchantment glint was added to the bone.
        // -->
        tagProcessor.registerTag(ElementTag.class, "glint", (_, object) -> BoneValues.get(object.bone(), "glint") instanceof ElementTag glint ? glint : new ElementTag(false));

        // <--[tag]
        // @attribute <BMBoneTag.relative_location>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the position of the bone relative to the model, as a LocationTag vector without a world.
        // It does not depend on where the model stands and which way it is turned: X is right and left, Y is up, Z is forward and back.
        // For the position in the world, use <@link tag BMBoneTag.location>.
        // -->
        tagProcessor.registerTag(LocationTag.class, "relative_location", (_, object) -> {
            ModelRotation rotation = object.bone().rotation();
            return new LocationTag(Vector.fromJOML(object.bone().hitBoxPosition().rotateY(rotation.radianY()).rotateX(rotation.radianX())));
        });

        // <--[tag]
        // @attribute <BMBoneTag.mount_control>
        // @returns MapTag
        // @mechanism BMBoneTag.mount_control
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns how a rider controls the model from this seat, in the format of <@link mechanism BMBoneTag.mount_control>.
        // Returns null if the bone has no hitbox.
        // -->
        tagProcessor.registerTag(MapTag.class, "mount_control", (_, object) -> {
            HitBox hitBox = object.bone().getHitBox();
            return hitBox == null ? null : SeatController.describe(hitBox.mountController());
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name mount_control
        // @plugin denizen-utilities, BetterModel
        // @input MapTag
        // @description
        // Changes how a rider controls the mob from this seat. The bone needs a hitbox, for example a seat bone (the 'p_' tag).
        // Specify any of these keys:
        // - type: 'walk' (the default), 'fly', 'none' for a passenger without control, or 'disabled' to forbid sitting down.
        // - speed: multiplies the speed of the ride. The default is 1, and the base is the movement speed of the mob.
        // - can_dismount: 'false' to keep the rider on the seat, until <@link mechanism BMBoneTag.dismount> is used. The default is 'true'.
        // - can_jump: 'false' to forbid jumping while walking. The default is 'true'.
        // - can_be_damaged_by_rider: 'true' to let the rider hurt the mob. The default is 'false'.
        // The type alone can be given instead of the map.
        //
        // The rider takes off with the jump key, and goes down with the sneak key.
        // As sneaking is used for that, a rider gets off a flying mob by clicking its model.
        //
        // Settings of bones are lost when the entity changes the world or is unloaded, for example with its chunk. To keep them, set them in <@link event bm model created>.
        // @tags
        // <BMBoneTag.mount_control>
        // @example
        // # Put the player on a dragon that flies twice as fast, and that the player cannot leave.
        // - define seat <[dragon].model.bone[seat]>
        // - adjust <[seat]> mount_control:[type=fly;speed=2;can_dismount=false]
        // - adjust <[seat]> mount:<player>
        // -->
        tagProcessor.registerMechanism("mount_control", false, ObjectTag.class, (object, mechanism, input) -> {
            MapTag map = input.canBeType(MapTag.class) ? input.asType(MapTag.class, mechanism.context) : null;
            if (map == null) {
                map = new MapTag();
                map.putObject("type", input);
            }
            SeatController controller = SeatController.parse(map);
            if (controller == null) {
                mechanism.echoError("Invalid mount control '" + input + "': the type must be 'walk', 'fly', 'none' or 'disabled', the speed must be a number, and the other keys are 'can_dismount', 'can_jump' and 'can_be_damaged_by_rider'.");
                return;
            }
            controller.apply(object.tracker(), object.bone());
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name hide_from
        // @plugin denizen-utilities, BetterModel
        // @input ListTag(PlayerTag)
        // @description
        // Hides the bone and its children from the specified players only. The others keep seeing it.
        // The nametag of the bone stays visible.
        // -->
        tagProcessor.registerMechanism("hide_from", false, ListTag.class, (object, mechanism, input) ->
                forPlayers(mechanism, input, "hide the bone from", player -> HiddenBones.hide(object.tracker(), object.bonePredicate, player)));

        // <--[mechanism]
        // @object BMBoneTag
        // @name show_to
        // @plugin denizen-utilities, BetterModel
        // @input ListTag(PlayerTag)
        // @description
        // Shows the bone and its children again to the players it was hidden from with <@link mechanism BMBoneTag.hide_from>.
        // -->
        tagProcessor.registerMechanism("show_to", false, ListTag.class, (object, mechanism, input) ->
                forPlayers(mechanism, input, "show the bone to", player -> HiddenBones.show(object.tracker(), object.bonePredicate, player)));

        // <--[mechanism]
        // @object BMBoneTag
        // @name glint
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Adds or removes the enchantment glint on the bone and its children.
        // @tags
        // <BMBoneTag.glint>
        // -->
        tagProcessor.registerMechanism("glint", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                BoneValues.update(object.tracker(), object.bonePredicate, TrackerUpdateAction.enchant(input.asBoolean()), "glint", input);
            }
        });

        // --- Mechanisms ---



        // <--[mechanism]
        // @object BMBoneTag
        // @name billboard
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Sets how the bone and its children turn to face the viewer: FIXED (they do not), VERTICAL, HORIZONTAL or CENTER.
        // @tags
        // <BMBoneTag.billboard>
        // -->
        tagProcessor.registerMechanism("billboard", false, ElementTag.class, (object, mechanism, input) -> {
            try {
                TrackerUpdateAction.Billboard action = TrackerUpdateAction.billboard(PlatformBillboard.valueOf(input.asString().toUpperCase()));
                BoneValues.update(object.tracker(), object.bonePredicate, action, "billboard", new ElementTag(input.asString().toUpperCase()));
            } catch (IllegalArgumentException e) {
                mechanism.echoError("Invalid billboard mode: " + input.asString());
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name view_range
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Decimal)
        // @description
        // Sets the view range for this bone and its children.
        // @tags
        // <BMBoneTag.view_range>
        // -->
        tagProcessor.registerMechanism("view_range", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireFloat()) {
                TrackerUpdateAction.ViewRange action = TrackerUpdateAction.viewRange(input.asFloat());
                BoneValues.update(object.tracker(), object.bonePredicate, action, "view_range", input);
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name glow
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Sets whether the bone and its children should glow.
        // @tags
        // <BMBoneTag.glow>
        // -->
        tagProcessor.registerMechanism("glow", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                TrackerUpdateAction.Glow action = TrackerUpdateAction.glow(input.asBoolean());
                BoneValues.update(object.tracker(), object.bonePredicate, action, "glow", input);
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name glow_color
        // @plugin denizen-utilities, BetterModel
        // @input ColorTag
        // @description
        // Sets the glow color for the bone and its children.
        // @tags
        // <BMBoneTag.glow_color>
        // -->
        tagProcessor.registerMechanism("glow_color", false, ColorTag.class, (object, _, input) -> {
            int color = (input.red << 16) | (input.green << 8) | (input.blue);
            TrackerUpdateAction.GlowColor action = TrackerUpdateAction.glowColor(color);
            BoneValues.update(object.tracker(), object.bonePredicate, action, "glow_color", input);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name tint
        // @plugin denizen-utilities, BetterModel
        // @input ColorTag
        // @description
        // Sets the tint color for the bone and its children.
        // @tags
        // <BMBoneTag.tint>
        // -->
        tagProcessor.registerMechanism("tint", false, ColorTag.class, (object, _, input) -> {
            int color = (input.red << 16) | (input.green << 8) | (input.blue);
            TrackerUpdateAction.Tint action = TrackerUpdateAction.tint(color);
            BoneValues.update(object.tracker(), object.bonePredicate, action, "tint", input);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name visible
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Sets whether the bone and its children are visible. A hidden bone stays hidden when its item, skin or texture is changed.
        // @tags
        // <BMBoneTag.is_visible>
        // -->
        tagProcessor.registerMechanism("visible", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                TrackerUpdateAction.TogglePart action = TrackerUpdateAction.togglePart(input.asBoolean());
                BoneValues.update(object.tracker(), object.bonePredicate, action, "visible", input);
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name rotation
        // @plugin denizen-utilities, BetterModel
        // @input QuaternionTag
        // @description
        // Sets a custom rotation modifier for the bone and its children.
        // -->
        tagProcessor.registerMechanism("rotation", false, QuaternionTag.class, (object, _, input) ->
                BoneRotations.setLocal(object.tracker(), object.bonePredicate, new Quaternionf(input.x, input.y, input.z, input.w).conjugate()));

        // <--[mechanism]
        // @object BMBoneTag
        // @name mount
        // @plugin denizen-utilities, BetterModel
        // @input EntityTag
        // @description
        // Mounts an entity onto this bone. The bone needs a hitbox, for example a seat bone (the 'p_' tag).
        // @tags
        // <BMBoneTag.passengers>
        // -->
        tagProcessor.registerMechanism("mount", false, EntityTag.class, (object, mechanism, input) -> {
            HitBox hitBox = object.bone().getHitBox();
            if (hitBox == null) {
                mechanism.echoError("Bone '" + object.name + "' does not have a hitbox/seat. Check your model tags.");
                return;
            }
            Entity entity = input.getBukkitEntity();
            if (entity == null) {
                mechanism.echoError("Cannot mount '" + input + "': the entity is not spawned.");
                return;
            }
            hitBox.mount(BukkitAdapter.adapt(entity));
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name dismount
        // @plugin denizen-utilities, BetterModel
        // @input EntityTag
        // @description
        // Dismounts a specific entity from this bone.
        // @tags
        // <BMBoneTag.passengers>
        // -->
        tagProcessor.registerMechanism("dismount", false, EntityTag.class, (object, _, input) -> {
            HitBox hitBox = object.bone().getHitBox();
            Entity entity = input.getBukkitEntity();
            if (hitBox != null && entity != null) {
                hitBox.dismount(BukkitAdapter.adapt(entity));
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name dismount_all
        // @plugin denizen-utilities, BetterModel
        // @input None
        // @description
        // Dismounts all entities from this bone.
        // @tags
        // <BMBoneTag.passengers>
        // -->
        tagProcessor.registerMechanism("dismount_all", false, (object, _) -> {
            HitBox hitBox = object.bone().getHitBox();
            if (hitBox != null) {
                hitBox.dismountAll();
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name item
        // @plugin denizen-utilities, BetterModel
        // @input ItemTag
        // @description
        // Changes the item display of this bone.
        // @tags
        // <BMBoneTag.item>
        // -->
        tagProcessor.registerMechanism("item", false, ItemTag.class, (object, _, input) -> {
            TransformedItemStack transformed = BetterModelUtils.getTransform(object.bone());
            TransformedItemStack result = TransformedItemStack.of(transformed.position(), transformed.offset(), transformed.scale(), BukkitAdapter.adapt(input.getItemStack()));
            BoneValues.setItem(object.bone(), result);
            object.tracker().forceUpdate(true);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name scale
        // @plugin denizen-utilities, BetterModel
        // @input LocationTag
        // @description
        // Sets the scale of the bone's item.
        // @tags
        // <BMBoneTag.scale>
        // -->
        tagProcessor.registerMechanism("scale", false, LocationTag.class, (object, _, input) -> {
            TransformedItemStack transformed = BetterModelUtils.getTransform(object.bone());
            TransformedItemStack result = TransformedItemStack.of(transformed.position(), transformed.offset(), input.toVector().toVector3f(), transformed.itemStack());
            BoneValues.setItem(object.bone(), result);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name translation
        // @plugin denizen-utilities, BetterModel
        // @input LocationTag
        // @description
        // Sets the translation of the bone's item.
        // @tags
        // <BMBoneTag.translation>
        // -->
        tagProcessor.registerMechanism("translation", false, LocationTag.class, (object, _, input) -> {
            TransformedItemStack transformed = BetterModelUtils.getTransform(object.bone());
            TransformedItemStack result = TransformedItemStack.of(input.toVector().toVector3f(), transformed.offset(), transformed.scale(), transformed.itemStack());
            BoneValues.setItem(object.bone(), result);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name brightness
        // @plugin denizen-utilities, BetterModel
        // @input MapTag
        // @description
        // Sets the brightness of the bone and its children, instead of the light around the model.
        // The map must contain both the 'block' and the 'sky' key, each with a level between 0 and 15.
        // @tags
        // <BMBoneTag.brightness>
        // @example
        // # Make the head of the model bright in the dark.
        // - adjust <[model].bone[head]> brightness:[block=15;sky=15]
        // -->
        tagProcessor.registerMechanism("brightness", false, MapTag.class, (object, mechanism, input) -> {
            int block = input.getElement("block", "-1").asInt();
            int sky = input.getElement("sky", "-1").asInt();
            if (block < 0 || block > 15) {
                mechanism.echoError("Invalid 'block' brightness, must be a number between 0 and 15.");
                return;
            }
            if (sky < 0 || sky > 15) {
                mechanism.echoError("Invalid 'sky' brightness, must be a number between 0 and 15.");
                return;
            }
            TrackerUpdateAction.Brightness action = TrackerUpdateAction.brightness(block, sky);
            BoneValues.update(object.tracker(), object.bonePredicate, action, "brightness", input);
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name skin
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Changes the skin of the bone and its children to the skin given by a PlayerTag, a player UUID, or a skin blob (as returned by <@link tag PlayerTag.skin_blob>, 'texture;signature').
        // This is especially useful when working with limb models.
        // -->
        tagProcessor.registerMechanism("skin", false, ObjectTag.class, (object, _, input) -> {
            changeSkin(object.tracker(), input, object.bone());
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name texture
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Switches the bone and its children to another texture variation, for example 'eyes:blue'.
        // Requires BetterModel 3.9.0 or newer. See <@link tag BMModelTag.textures> for the available names.
        // @tags
        // <BMModelTag.textures>
        // -->
        tagProcessor.registerMechanism("texture", false, ElementTag.class, (object, mechanism, input) ->
                BetterModelUtils.setTexture(mechanism, object.tracker(), object.bonePredicate, input.asString()));

        // <--[mechanism]
        // @object BMBoneTag
        // @name interpolation_duration
        // @plugin denizen-utilities, BetterModel
        // @input DurationTag
        // @description
        // Sets how long the client smooths each movement of the bone and its children.
        // -->
        tagProcessor.registerMechanism("interpolation_duration", false, DurationTag.class, (object, _, input) ->
                object.tracker().update(TrackerUpdateAction.moveDuration(input.getTicksAsInt()), object.bonePredicate));

        // <--[mechanism]
        // @object BMBoneTag
        // @name shadow_radius
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Decimal)
        // @description
        // Sets the radius of the shadow under the bone and its children.
        // @tags
        // <BMBoneTag.shadow_radius>
        // -->
        tagProcessor.registerMechanism("shadow_radius", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireFloat()) {
                setShadowRadius(object.tracker(), object.bonePredicate, input);
            }
        });

        // <--[mechanism]
        // @object BMBoneTag
        // @name nametag
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Shows a text above the bone, like the name above a player. Give no input to clear the text.
        // Everyone who sees the model sees the text, except a player who wears the model themselves.
        // -->
        tagProcessor.registerMechanism("nametag", false, (object, mechanism) -> {
            RenderedBone bone = object.bone();
            boolean visible = mechanism.hasValue();
            if (visible) {
                object.tracker().createNametag(BonePredicate.from(candidate -> candidate == bone), (_, _) -> {});
            }
            ModelNametag nametag = bone.getNametag();
            if (nametag != null) {
                nametag.component(visible ? Compatibility.get().parse(mechanism.getValue().asString()) : null);
                nametag.alwaysVisible(visible);
            }
        });
    }

    private static void forPlayers(Mechanism mechanism, ListTag input, String action, Consumer<PlatformPlayer> handler) {
        for (PlayerTag player : input.filter(PlayerTag.class, mechanism.context)) {
            if (player.getPlayerEntity() == null) {
                mechanism.echoError("Cannot " + action + " '" + player.getName() + "': the player is not online.");
                continue;
            }
            handler.accept(BukkitAdapter.adapt(player.getPlayerEntity()));
        }
    }

    static void setShadowRadius(Tracker tracker, BonePredicate predicate, ElementTag input) {
        float radius = input.asFloat();
        if (tracker.tryUpdate((bone, bonePredicate) -> bone.applyAtDisplay(bonePredicate, display -> display.shadowRadius(radius)), predicate)) {
            tracker.forceUpdate(true);
        }
        BoneValues.set(tracker, predicate, "shadow_radius", input);
    }

    @Override
    public ObjectTag getObjectAttribute(Attribute attribute) {
        return tagProcessor.getObjectAttribute(this, attribute);
    }

    @Override
    public void adjust(Mechanism mechanism) {
        tagProcessor.processMechanism(this, mechanism);
    }

    @Override
    public void applyProperty(Mechanism mechanism) {
        adjust(mechanism);
    }
}