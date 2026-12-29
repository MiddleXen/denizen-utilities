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
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.bridges.bettermodel.BoneRotations;
import com.isnsest.denizenutilities.bridges.bettermodel.BoneValues;
import com.isnsest.denizenutilities.bridges.bettermodel.EntityHiding;
import com.isnsest.denizenutilities.bridges.bettermodel.ModelAnimations;
import com.isnsest.denizenutilities.bridges.bettermodel.ModelValues;
import com.isnsest.denizenutilities.bridges.bettermodel.RotationLimits;
import com.isnsest.denizenutilities.bridges.bettermodel.SummonedModels;
import com.isnsest.denizenutilities.util.DenizenM;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.RunningAnimation;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.entity.BaseBukkitEntity;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.bukkit.platform.BukkitPlayer;
import kr.toxicity.model.api.data.renderer.RenderPipeline;
import kr.toxicity.model.api.platform.PlatformBillboard;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import kr.toxicity.model.api.tracker.ModelScaler;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils.changeSkin;

// <--[ObjectType]
// @name BMActiveModelTag
// @prefix bmactivemodel
// @base ElementTag
// @ExampleTagBase player.model[steve]
// @format
// The identity format for a BMActiveModelTag is the UUID of the entity and the model name, separated by a slash.
// For models summoned with <@link command bmsummon>, a unique ID is used in place of the entity UUID. It stays valid until the model is removed.
// If the model is not persistent, it is removed when the server stops.
//
// @plugin denizen-utilities, BetterModel
// @description
// A BMActiveModelTag represents an active BetterModel tracker instance.
// To modify specific parts, use <@link tag BMActiveModelTag.bone>.
// To get the model of an entity, use <@link tag EntityTag.model>. For the model file itself, see <@link objecttype BMModelTag>.
//
// -->
public class BMActiveModelTag implements ObjectTag, Adjustable {

    @Fetchable("bmactivemodel")
    public static BMActiveModelTag valueOf(String string, TagContext context) {
        if (string == null || string.isEmpty()) return null;
        if (CoreUtilities.toLowerCase(string).startsWith("bmactivemodel@")) {
            string = string.substring("bmactivemodel@".length());
        }
        String[] split = string.split("/", 2);
        if (split.length < 2) return null;
        try {
            UUID uuid = UUID.fromString(split[0]);
            String modelName = split[1];
            Tracker tracker = findTracker(uuid, modelName);
            return tracker == null ? null : new BMActiveModelTag(tracker);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean matches(String input) {
        return input != null && input.startsWith("bmactivemodel@");
    }

    static Tracker findTracker(UUID id, String name) {
        EntityTrackerRegistry registry = BetterModel.registryOrNull(id);
        if (registry != null) {
            return registry.tracker(name);
        }
        DummyTracker summoned = SummonedModels.get(id);
        return summoned != null && summoned.name().equals(name) ? summoned : null;
    }

    private static UUID idOf(Tracker tracker) {
        return tracker instanceof EntityTracker entityTracker ? entityTracker.registry().uuid() : SummonedModels.idOf((DummyTracker) tracker);
    }

    private final UUID id;
    private volatile Tracker tracker;
    private String prefix = "bmactivemodel";

    public BMActiveModelTag(EntityTracker tracker) {
        this((Tracker) tracker);
    }

    public BMActiveModelTag(Tracker tracker) {
        this.tracker = tracker;
        this.id = idOf(tracker);
    }

    public EntityTracker getTracker() {
        return getModelTracker() instanceof EntityTracker entityTracker ? entityTracker : null;
    }

    public Tracker getModelTracker() {
        if (tracker.isClosed()) {
            Tracker current = findTracker(id, tracker.name());
            if (current != null) {
                tracker = current;
            }
        }
        return tracker;
    }

    public EntityTag getEntity() {
        Entity entity = tracker instanceof EntityTracker ? Bukkit.getEntity(id) : null;
        return entity == null ? null : new EntityTag(entity);
    }

    public EntityTag getSourceEntity() {
        return tracker instanceof EntityTracker entityTracker && entityTracker.sourceEntity() instanceof BaseBukkitEntity source ? new EntityTag(source.entity()) : null;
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
        return "bmactivemodel@" + id + "/" + tracker.name();
    }

    @Override
    public String identifySimple() {
        return identify();
    }

    @Override
    public Object getJavaObject() {
        return tracker;
    }

    @Override
    public String toString() {
        return identify();
    }

    public static final ObjectTagProcessor<BMActiveModelTag> tagProcessor = new ObjectTagProcessor<>();

    public static void register() {

        // <--[tag]
        // @attribute <BMActiveModelTag.name>
        // @returns ElementTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the name of the model.
        // -->
        tagProcessor.registerTag(ElementTag.class, "name", (_, object) -> new ElementTag(object.getModelTracker().name()));

        // <--[tag]
        // @attribute <BMActiveModelTag.bone[<bone_name>]>
        // @returns BMBoneTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a specific bone from this model.
        // The prefixes that give a bone its role, such as 'p_' for seats, are not a part of the name: the bone 'p_seat' is found as 'seat'.
        // -->
        tagProcessor.registerTag(BMBoneTag.class, ElementTag.class, "bone", (_, object, input) -> {
            RenderedBone bone = object.getModelTracker().bone(input.toString());
            return bone == null ? null : new BMBoneTag(object.getModelTracker(), bone);
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.bones>
        // @returns MapTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a map of all bones in this model. The keys are the bone names, and the values are BMBoneTags.
        // -->
        tagProcessor.registerTag(MapTag.class, "bones", (_, object) -> {
            MapTag mapTag = new MapTag();
            for (RenderedBone bone : object.getModelTracker().bones()) {
                mapTag.putObject(bone.name().name(), new BMBoneTag(object.getModelTracker(), bone));
            }
            return mapTag;
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.type>
        // @returns ElementTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the type of the model.
        // Possible values: PLAYER or GENERAL.
        // -->
        tagProcessor.registerTag(ElementTag.class, "type", (_, object) -> new ElementTag(object.getModelTracker().getPipeline().getParent().type().name()));

        // <--[tag]
        // @attribute <BMActiveModelTag.running_animation>
        // @returns ElementTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the name of the animation currently running on the model.
        // Add .type to get the loop mode (e.g., play_once, loop, hold_on_last).
        // -->
        tagProcessor.registerTag(ElementTag.class, "running_animation", (attribute, object) -> {
            RunningAnimation runningAnimation = object.getModelTracker().getPipeline().runningAnimation();
            if (runningAnimation == null) { return null; }
            if (attribute.startsWith("type", 2)) {
                attribute.fulfill(1);
                return new ElementTag(CoreUtilities.toLowerCase(runningAnimation.type().name()));
            }
            return new ElementTag(runningAnimation.name());
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.running_animations>
        // @returns ListTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the names of all animations currently running on the model, for example when different bones play different animations.
        // Animations that BetterModel plays by itself, such as idle and walk, are only listed while at least one bone shows them.
        // Animations played only for specific players are not listed.
        // -->
        tagProcessor.registerTag(ListTag.class, "running_animations", (_, object) -> {
            Tracker tracker = object.getModelTracker();
            Set<String> names = new LinkedHashSet<>();
            for (RenderedBone bone : tracker.bones()) {
                RunningAnimation animation = bone.runningAnimation();
                if (animation != null) {
                    names.add(animation.name());
                }
            }
            names.addAll(ModelAnimations.running(tracker));
            return new ListTag(names);
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.animation_duration[<animation>]>
        // @returns DurationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the total duration of the specified animation for this model.
        // -->
        tagProcessor.registerTag(DurationTag.class, ElementTag.class, "animation_duration", (_, object, input) -> {
            return object.getModelTracker().renderer().animation(input.asString())
                    .map(anim -> new DurationTag(anim.length()))
                    .orElse(null);
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.animations>
        // @returns ListTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of all available animation names configured for this model.
        // -->
        tagProcessor.registerTag(ListTag.class, "animations", (_, object) -> {
            return new ListTag(object.getModelTracker().renderer().animations().keySet());
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.viewers>
        // @returns ListTag(PlayerTag)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of all players who are currently viewing this model.
        // -->
        tagProcessor.registerTag(ListTag.class, "viewers", (_, object) -> {
            ListTag list = new ListTag();
            RenderPipeline pipeline = object.getModelTracker().getPipeline();
            pipeline.viewedPlayer().filter(handler -> !pipeline.isHide(handler.player())).forEach(handler -> {
                if (handler.player() instanceof BukkitPlayer bukkitPlayer) {
                    list.addObject(new PlayerTag(bukkitPlayer.source()));
                }
            });
            return list;
        });

        // <--[tag]
        // @attribute <BMActiveModelTag.entity>
        // @returns EntityTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the underlying Bukkit entity that this active model is attached to.
        // Returns null for models summoned with <@link command bmsummon>.
        // -->
        tagProcessor.registerTag(EntityTag.class, "entity", (_, object) -> object.getEntity());
        DenizenM.markTagsMainThreadOnly(tagProcessor, "entity");

        // <--[tag]
        // @attribute <BMActiveModelTag.location>
        // @returns LocationTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the current location of the model.
        // For models attached to an entity, this is the location of the entity.
        // @mechanism BMActiveModelTag.location
        // -->
        tagProcessor.registerTag(LocationTag.class, "location", (_, object) -> new LocationTag(SummonedModels.locationOf(object.getModelTracker())));

        // <--[tag]
        // @attribute <BMActiveModelTag.is_summoned>
        // @returns ElementTag(Boolean)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the model was summoned at a location with <@link command bmsummon>, instead of being attached to an entity.
        // -->
        tagProcessor.registerTag(ElementTag.class, "is_summoned", (_, object) -> new ElementTag(object.getModelTracker() instanceof DummyTracker));

        // <--[tag]
        // @attribute <BMActiveModelTag.is_spawned>
        // @returns ElementTag(Boolean)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the model still exists. Returns false once the model has been removed.
        // -->
        tagProcessor.registerTag(ElementTag.class, "is_spawned", (_, object) -> new ElementTag(!object.getModelTracker().isClosed()));

        // <--[tag]
        // @attribute <BMActiveModelTag.height>
        // @returns ElementTag(Decimal)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the height of the model in blocks, for example to place a text above its head.
        // -->
        tagProcessor.registerTag(ElementTag.class, "height", (_, object) -> new ElementTag(object.getModelTracker().height()));

        // <--[tag]
        // @attribute <BMActiveModelTag.is_paused>
        // @returns ElementTag(Boolean)
        // @mechanism BMActiveModelTag.paused
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the animations of the model are paused.
        // -->
        tagProcessor.registerTag(ElementTag.class, "is_paused", (_, object) -> new ElementTag(ModelAnimations.isPaused(object.getModelTracker())));

        // <--[tag]
        // @attribute <BMActiveModelTag.rotation_locked>
        // @returns ElementTag(Boolean)
        // @mechanism BMActiveModelTag.rotation_locked
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns whether the model stopped turning after its entity.
        // -->
        tagProcessor.registerTag(ElementTag.class, "rotation_locked", (_, object) -> new ElementTag(ModelValues.isSet(object.getModelTracker(), "rotation_locked")));

        // <--[tag]
        // @attribute <BMActiveModelTag.rotation_limits>
        // @returns MapTag
        // @mechanism BMActiveModelTag.rotation_limits
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the rotation limits set by <@link mechanism BMActiveModelTag.rotation_limits>, if any.
        // -->
        tagProcessor.registerTag(MapTag.class, "rotation_limits", (_, object) -> (MapTag) ModelValues.get(object.getModelTracker(), "rotation_limits"));

        // <--[tag]
        // @attribute <BMActiveModelTag.hide_entity>
        // @returns ListTag
        // @mechanism BMActiveModelTag.hide_entity
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns what the model hides from the entity behind it: any of 'body', 'equipment', 'fire', 'glowing'.
        // -->
        tagProcessor.registerTag(ListTag.class, "hide_entity", (_, object) ->
                object.getTracker() == null ? null : EntityHiding.describe(object.getTracker().hideOption()));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name paused
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Freezes the model in its current pose, or lets its animations continue from there.
        // The model still moves and turns together with its entity.
        // @tags
        // <BMActiveModelTag.is_paused>
        // -->
        tagProcessor.registerMechanism("paused", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                ModelAnimations.setPaused(object.getModelTracker(), input.asBoolean());
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name rotation_locked
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Stops the body and the head of the model from turning after the entity, or lets them turn again.
        // Works only for models attached to an entity.
        // @tags
        // <BMActiveModelTag.rotation_locked>
        // -->
        tagProcessor.registerMechanism("rotation_locked", false, ElementTag.class, (object, mechanism, input) -> {
            if (!mechanism.requireBoolean() || !requireEntity(object, mechanism)) {
                return;
            }
            object.getTracker().bodyRotator().lockRotation(input.asBoolean());
            ModelValues.set(object.getModelTracker(), "rotation_locked", input.asBoolean() ? new ElementTag(true) : null);
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name rotation_limits
        // @plugin denizen-utilities, BetterModel
        // @input MapTag
        // @description
        // Changes how the head and the body of the model turn after the entity.
        // Works only for models attached to an entity. Specify any of these keys, the others get their default value:
        // - max_head: how far the head turns from the body, in degrees. The default is 75, and 0 keeps the head straight.
        // - min_head: the limit for the other side, for example -20. By default both sides are equal.
        // - max_body: how far the body may stay behind the head, in degrees. The default is 75.
        // - min_body: the limit for the other side. By default both sides are equal.
        // - stable: how far the body may differ from the movement direction while walking, in degrees. The default is 15.
        // - delay: how long the entity must stand still before the body turns after the head. The default is 10t.
        // - duration: how long that turn takes. The default is 10t.
        // - player_mode: 'true' to take the body rotation directly from the entity, like for player models.
        // Give no input to restore the defaults.
        // @tags
        // <BMActiveModelTag.rotation_limits>
        // @example
        // # Let the head look around freely while the body of a standing mob almost never turns.
        // - adjust <[entity].model> rotation_limits:[max_head=90;delay=1h]
        // -->
        tagProcessor.registerMechanism("rotation_limits", false, (object, mechanism) -> {
            if (!requireEntity(object, mechanism)) {
                return;
            }
            MapTag input = null;
            if (mechanism.hasValue()) {
                input = mechanism.valueAsType(MapTag.class);
                if (input == null) {
                    mechanism.echoError("The rotation limits must be a MapTag.");
                    return;
                }
            }
            if (RotationLimits.apply(mechanism, object.getTracker().bodyRotator(), input == null ? new MapTag() : input)) {
                ModelValues.set(object.getModelTracker(), "rotation_limits", input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name hide_entity
        // @plugin denizen-utilities, BetterModel
        // @input ListTag
        // @description
        // Chooses what the model hides from the entity behind it: 'true' hides everything, which is the default,
        // 'false' keeps the entity fully visible together with the model, for example for wings or a backpack on a player.
        // To hide only some parts, list them: 'body', 'equipment', 'fire', 'glowing'.
        // If an entity has several models, a part is hidden when at least one of them hides it.
        // @tags
        // <BMActiveModelTag.hide_entity>
        // @example
        // # Give wings to the player without hiding the player.
        // - bmmodel entity:<player> model:wings:
        //     hide_entity: false
        // -->
        tagProcessor.registerMechanism("hide_entity", false, ListTag.class, (object, mechanism, input) -> {
            if (requireEntity(object, mechanism)) {
                EntityHiding.apply(mechanism, object.getTracker(), input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name glint
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Adds or removes the enchantment glint on all bones of the model.
        // @tags
        // <BMBoneTag.glint>
        // -->
        tagProcessor.registerMechanism("glint", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.enchant(input.asBoolean()), "glint", input);
            }
        });

        // --- Mechanisms ---

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name location
        // @plugin denizen-utilities, BetterModel
        // @input LocationTag
        // @description
        // Moves a model summoned with <@link command bmsummon> to another location.
        // Models attached to an entity always follow it. Move the entity instead.
        // @tags
        // <BMActiveModelTag.location>
        // -->
        tagProcessor.registerMechanism("location", false, LocationTag.class, (object, mechanism, input) -> {
            if (!(object.getModelTracker() instanceof DummyTracker summoned)) {
                mechanism.echoError("Only models summoned with 'bmsummon' can be moved. Move the entity instead.");
                return;
            }
            if (input.getWorld() == null) {
                mechanism.echoError("Cannot move the model: the location has no world.");
                return;
            }
            SummonedModels.teleport(summoned, input);
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name texture
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Switches the model to another texture variation, for example 'skin:winter'.
        // The other texture groups of the model stay as they are.
        // Requires BetterModel 3.9.0 or newer. See <@link tag BMModelTag.textures> for the available names.
        // @tags
        // <BMModelTag.textures>
        // -->
        tagProcessor.registerMechanism("texture", false, ElementTag.class, (object, mechanism, input) ->
                BetterModelUtils.setTexture(mechanism, object.getModelTracker(), BonePredicate.TRUE, input.asString()));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name shuffle_textures
        // @plugin denizen-utilities, BetterModel
        // @input None
        // @description
        // Picks a random texture in every texture group of the model.
        // Requires BetterModel 3.9.0 or newer.
        // -->
        tagProcessor.registerMechanism("shuffle_textures", false, (object, mechanism) ->
                BetterModelUtils.updateTextures(mechanism, object.getModelTracker(), BonePredicate.TRUE, "SHUFFLE"));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name reset_textures
        // @plugin denizen-utilities, BetterModel
        // @input None
        // @description
        // Returns every texture group of the model to its default texture.
        // Requires BetterModel 3.9.0 or newer.
        // -->
        tagProcessor.registerMechanism("reset_textures", false, (object, mechanism) ->
                BetterModelUtils.updateTextures(mechanism, object.getModelTracker(), BonePredicate.TRUE, "INIT"));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name interpolation_duration
        // @plugin denizen-utilities, BetterModel
        // @input DurationTag
        // @description
        // Sets how long the client smooths each movement of ALL bones in the model.
        // -->
        tagProcessor.registerMechanism("interpolation_duration", false, DurationTag.class, (object, _, input) ->
                object.getModelTracker().update(TrackerUpdateAction.moveDuration(input.getTicksAsInt())));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name shadow_radius
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Decimal)
        // @description
        // Sets the radius of the shadow under ALL bones in the model.
        // @tags
        // <BMBoneTag.shadow_radius>
        // -->
        tagProcessor.registerMechanism("shadow_radius", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireFloat()) {
                BMBoneTag.setShadowRadius(object.getModelTracker(), BonePredicate.TRUE, input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name billboard
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Sets how ALL bones in the model turn to face the viewer: FIXED (they do not), VERTICAL, HORIZONTAL or CENTER.
        // @tags
        // <BMBoneTag.billboard>
        // -->
        tagProcessor.registerMechanism("billboard", false, ElementTag.class, (object, mechanism, input) -> {
            try {
                BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.billboard(PlatformBillboard.valueOf(input.asString().toUpperCase())), "billboard", new ElementTag(input.asString().toUpperCase()));
            } catch (IllegalArgumentException e) {
                mechanism.echoError("Invalid billboard mode: " + input.asString());
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name view_range
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Decimal)
        // @description
        // Globally sets the view range for ALL bones in this model.
        // @tags
        // <BMBoneTag.view_range>
        // -->
        tagProcessor.registerMechanism("view_range", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireFloat()) {
                BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.viewRange(input.asFloat()), "view_range", input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name glow
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Globally sets whether the ENTIRE model should glow.
        // @tags
        // <BMBoneTag.glow>
        // -->
        tagProcessor.registerMechanism("glow", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.glow(input.asBoolean()), "glow", input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name glow_color
        // @plugin denizen-utilities, BetterModel
        // @input ColorTag
        // @description
        // Globally sets the glow color for ALL bones in the model.
        // @tags
        // <BMBoneTag.glow_color>
        // -->
        tagProcessor.registerMechanism("glow_color", false, ColorTag.class, (object, _, input) -> {
            int color = (input.red << 16) | (input.green << 8) | (input.blue);
            BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.glowColor(color), "glow_color", input);
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name tint
        // @plugin denizen-utilities, BetterModel
        // @input ColorTag
        // @description
        // Globally sets the tint color for ALL bones in the model.
        // @tags
        // <BMBoneTag.tint>
        // -->
        tagProcessor.registerMechanism("tint", false, ColorTag.class, (object, _, input) -> {
            int color = (input.red << 16) | (input.green << 8) | (input.blue);
            BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.tint(color), "tint", input);
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name visible
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Boolean)
        // @description
        // Globally toggles the visibility of the ENTIRE model.
        // @tags
        // <BMBoneTag.is_visible>
        // -->
        tagProcessor.registerMechanism("visible", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireBoolean()) {
                BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.togglePart(input.asBoolean()), "visible", input);
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name rotation
        // @plugin denizen-utilities, BetterModel
        // @input QuaternionTag
        // @description
        // Sets a custom rotation modifier for all bones.
        // -->
        tagProcessor.registerMechanism("rotation", false, QuaternionTag.class, (object, _, input) ->
                BoneRotations.setLocal(object.getModelTracker(), BonePredicate.TRUE, new Quaternionf(input.x, input.y, input.z, input.w).conjugate()));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name item
        // @plugin denizen-utilities, BetterModel
        // @input ItemTag
        // @description
        // Globally overrides the item displayed on ALL bones in the model.
        // @tags
        // <BMBoneTag.item>
        // -->
        tagProcessor.registerMechanism("item", false, ItemTag.class, (object, _, input) -> {
            for (RenderedBone bone : object.getModelTracker().bones()) {
                updateBone(bone, t -> TransformedItemStack.of(t.position(), t.offset(), t.scale(), BukkitAdapter.adapt(input.getItemStack())));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name scale
        // @plugin denizen-utilities, BetterModel
        // @input LocationTag
        // @description
        // Globally overrides the scale for ALL bones in the model.
        // @tags
        // <BMBoneTag.scale>
        // -->
        tagProcessor.registerMechanism("scale", false, LocationTag.class, (object, _, input) -> {
            for (RenderedBone bone : object.getModelTracker().bones()) {
                updateBone(bone, t -> TransformedItemStack.of(t.position(), t.offset(), input.toVector().toVector3f(), t.itemStack()));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name model_scale
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag(Decimal)
        // @description
        // Uniformly overrides the scale for the entire model.
        // Unlike the 'scale' mechanism which applies a flat scale override to ALL individual bones (often warping or breaking bone pivots),
        // 'model_scale' scales the entire model tracker uniformly, preserving relative bone positions, geometry, and pivot points.
        // -->
        tagProcessor.registerMechanism("model_scale", false, ElementTag.class, (object, mechanism, input) -> {
            if (mechanism.requireFloat()) {
                object.getModelTracker().scaler(ModelScaler.value(input.asFloat()));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name model_rotation
        // @plugin denizen-utilities, BetterModel
        // @input QuaternionTag
        // @description
        // Rotates the entire model as a single object.
        // Unlike 'rotation' (which spins each bone separately around its own center),
        // this turns the whole model while keeping all its parts attached and aligned together.
        // -->
        tagProcessor.registerMechanism("model_rotation", false, QuaternionTag.class, (object, _, input) ->
                BoneRotations.setGlobal(object.getModelTracker(), BonePredicate.TRUE, new Quaternionf(input.x, input.y, input.z, input.w).conjugate()));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name translation
        // @plugin denizen-utilities, BetterModel
        // @input LocationTag
        // @description
        // Globally overrides the translation for ALL bones in the model.
        // @tags
        // <BMBoneTag.translation>
        // -->
        tagProcessor.registerMechanism("translation", false, LocationTag.class, (object, _, input) -> {
            for (RenderedBone bone : object.getModelTracker().bones()) {
                updateBone(bone, t -> TransformedItemStack.of(input.toVector().toVector3f(), t.offset(), t.scale(), t.itemStack()));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name brightness
        // @plugin denizen-utilities, BetterModel
        // @input MapTag
        // @description
        // Sets the brightness of ALL bones in the model, instead of the light around the model.
        // The map must contain both the 'block' and the 'sky' key, each with a level between 0 and 15.
        // @tags
        // <BMBoneTag.brightness>
        // @example
        // # Make the model bright in the dark.
        // - adjust <[model]> brightness:[block=15;sky=15]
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
            BoneValues.update(object.getModelTracker(), BonePredicate.TRUE, TrackerUpdateAction.brightness(block, sky), "brightness", input);
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name hide_from
        // @plugin denizen-utilities, BetterModel
        // @input ListTag(PlayerTag)
        // @description
        // Hides the entire model from the specified list of players.
        // @tags
        // <BMActiveModelTag.viewers>
        // -->
        tagProcessor.registerMechanism("hide_from", false, ListTag.class, (object, mechanism, input) -> {
            Tracker tracker = object.getModelTracker();
            for (PlayerTag pTag : input.filter(PlayerTag.class, mechanism.context)) {
                Player p = pTag.getPlayerEntity();
                if (p == null) {
                    mechanism.echoError("Cannot hide the model from '" + pTag.getName() + "': the player is not online.");
                    continue;
                }
                tracker.hide(BukkitAdapter.adapt(p));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name show_to
        // @plugin denizen-utilities, BetterModel
        // @input ListTag(PlayerTag)
        // @description
        // Makes the model visible again to the specified list of players if it was previously hidden.
        // @tags
        // <BMActiveModelTag.viewers>
        // -->
        tagProcessor.registerMechanism("show_to", false, ListTag.class, (object, mechanism, input) -> {
            Tracker tracker = object.getModelTracker();
            for (PlayerTag pTag : input.filter(PlayerTag.class, mechanism.context)) {
                Player p = pTag.getPlayerEntity();
                if (p == null) {
                    mechanism.echoError("Cannot show the model to '" + pTag.getName() + "': the player is not online.");
                    continue;
                }
                tracker.show(BukkitAdapter.adapt(p));
            }
        });

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name skin
        // @plugin denizen-utilities, BetterModel
        // @input ElementTag
        // @description
        // Changes the skin of the active model to the skin given by a PlayerTag, a player UUID, or a skin blob (as returned by <@link tag PlayerTag.skin_blob>, 'texture;signature').
        // This is especially useful when working with limb models.
        // -->
        tagProcessor.registerMechanism("skin", false, ObjectTag.class, (object, _, input) ->
                changeSkin(object.getModelTracker(), input));

        // <--[mechanism]
        // @object BMActiveModelTag
        // @name force_update
        // @plugin denizen-utilities, BetterModel
        // @input None
        // @description
        // Manually forces a full synchronization update (bones, metadata, and hitboxes) for the model.
        // -->
        tagProcessor.registerMechanism("force_update", false, (object, _) ->
                object.getModelTracker().forceUpdate(true));
    }

    private static boolean requireEntity(BMActiveModelTag object, Mechanism mechanism) {
        if (object.getTracker() == null) {
            mechanism.echoError("This works only for models attached to an entity, not for models summoned with 'bmsummon'.");
            return false;
        }
        return true;
    }

    public static void updateBone(RenderedBone bone, TransformedItemStack itemStack) {
        BoneValues.setItem(bone, itemStack);
    }

    public static void updateBone(RenderedBone bone, UnaryOperator<TransformedItemStack> mapper) {
        TransformedItemStack current = BetterModelUtils.getTransform(bone);
        BoneValues.setItem(bone, mapper.apply(current));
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