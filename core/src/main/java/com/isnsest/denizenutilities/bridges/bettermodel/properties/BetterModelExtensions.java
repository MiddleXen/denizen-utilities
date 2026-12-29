package com.isnsest.denizenutilities.bridges.bettermodel.properties;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizen.objects.ItemTag;
import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.tags.core.ServerTagBase;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.ListTag;
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.bridges.bettermodel.SkinPartsManager;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMBoneTag;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMModelTag;
import com.isnsest.denizenutilities.util.DenizenM;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitItemStack;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.util.TransformedItemStack;

public class BetterModelExtensions {

    public static void register() {
        // <--[tag]
        // @attribute <EntityTag.model[(<model_name>)]>
        // @returns BMActiveModelTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the BetterModel model with the specified name that is attached to the entity.
        // If no name is provided, returns the first active model.
        // -->
        EntityTag.tagProcessor.registerTag(BMActiveModelTag.class, "model", (attribute, object) -> {
            return BetterModel.registry(object.getUUID()).map(registry -> {
                EntityTracker tracker = attribute.hasParam() ? registry.tracker(attribute.getParam()) : registry.first();
                if (tracker == null) return null;
                return new BMActiveModelTag(tracker);
            }).orElse(null);
        });

        // <--[tag]
        // @attribute <EntityTag.models>
        // @returns ListTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of all BetterModel model names currently active on the entity.
        // -->
        EntityTag.tagProcessor.registerTag(ListTag.class, "models", (_, object) -> {
            ListTag list = new ListTag();
            BetterModel.registry(object.getUUID()).ifPresent(registry -> {
                for (EntityTracker t : registry.trackers()) {
                    list.add(t.name());
                }
            });
            return list;
        });

        // <--[tag]
        // @attribute <PlayerTag.limb>
        // @returns BMActiveModelTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the player animation model the player currently wears, for example after <@link command bmlimb>.
        // Returns null if there is none.
        // -->
        PlayerTag.tagProcessor.registerTag(BMActiveModelTag.class, "limb", (_, object) -> {
            return BetterModel.registry(object.getUUID())
                    .flatMap(reg -> reg.trackers().stream()
                            .filter(t -> t.getPipeline().getParent().type() == ModelRenderer.Type.PLAYER)
                            .findFirst()
                            .map(BMActiveModelTag::new))
                    .orElse(null);
        });

        // <--[tag]
        // @attribute <PlayerTag.bm_part[<part_name>]>
        // @returns ItemTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns an item that looks like the specified part of the player's skin.
        // The part names must be in lowercase: head, chest, waist, hip, left_arm, left_forearm, right_arm, right_forearm, left_leg, left_foreleg, right_leg, right_foreleg, cape.
        // Returns null if there is no such part, the player has no cape, or the skin is not loaded yet.
        // Skins are loaded when a player joins. For an offline player, the first use of the tag starts the loading.
        // -->
        PlayerTag.tagProcessor.registerTag(ItemTag.class, ElementTag.class, "bm_part", (_, player, name) -> {
            TransformedItemStack t = SkinPartsManager.skinPartNow(player.getUUID(), name.asString());
            return t == null ? null : new ItemTag(((BukkitItemStack) t.itemStack()).source());
        });

        // <--[tag]
        // @attribute <server.bm_models>
        // @returns ListTag(BMModelTag)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of all models loaded by BetterModel.
        // -->
        ServerTagBase.instance.tagProcessor.registerTag(ListTag.class, "bm_models", (_, _) -> new ListTag(BetterModel.models(), BMModelTag::new));

        // <--[tag]
        // @attribute <server.bm_limbs>
        // @returns ListTag(BMModelTag)
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns a list of all player animation models (limbs) loaded by BetterModel.
        // -->
        ServerTagBase.instance.tagProcessor.registerTag(ListTag.class, "bm_limbs", (_, _) -> new ListTag(BetterModel.limbs(), BMModelTag::new));

        // <--[tag]
        // @attribute <EntityTag.bm_bone>
        // @returns BMBoneTag
        // @plugin denizen-utilities, BetterModel
        // @description
        // Returns the bone of a BetterModel model that this hitbox entity belongs to.
        // A player that looks at a model looks at one of its invisible hitbox entities, so this tells which part of the model it is.
        // Returns null if the entity is not a hitbox of a model. For the model itself, use <@link tag BMBoneTag.model>.
        // @example
        // # Tell the player which part of the model is under the crosshair.
        // - narrate "This is <player.target.bm_bone.name.if_null[not a model]>."
        // -->
        EntityTag.tagProcessor.registerTag(BMBoneTag.class, "bm_bone", (_, object) -> {
            if (!(object.getBukkitEntity() instanceof HitBox hitBox)) {
                return null;
            }
            Tracker tracker = BetterModelUtils.trackerOf(hitBox);
            return tracker == null ? null : new BMBoneTag(tracker, hitBox.positionSource());
        });

        DenizenM.markTagsAsyncSafe(EntityTag.tagProcessor, "entity", "model", "models");
        DenizenM.markTagsAsyncSafe(PlayerTag.tagProcessor, "player", "model", "models", "limb", "bm_part");
    }
}
