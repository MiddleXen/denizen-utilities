package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.DenizenUtilities;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.bone.BoneRenderContext;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.bukkit.platform.BukkitPlayer;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.data.renderer.RenderSource;
import kr.toxicity.model.api.event.CloseTrackerEvent;
import kr.toxicity.model.api.manager.ProfileManager;
import kr.toxicity.model.api.manager.SkinManager;
import kr.toxicity.model.api.nms.HitBox;
import kr.toxicity.model.api.platform.PlatformPlayer;
import kr.toxicity.model.api.profile.ModelProfile;
import kr.toxicity.model.api.profile.ModelProfileInfo;
import kr.toxicity.model.api.profile.ModelProfileSkin;
import kr.toxicity.model.api.skin.SkinData;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import kr.toxicity.model.api.tracker.Tracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import kr.toxicity.model.api.util.function.BonePredicate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag.updateBone;

public class BetterModelUtils {

    // Statically cached with setAccessible(true) for near-zero overhead, equivalent to direct field access
    private static final Field ITEM_STACK_FIELD;

    static {
        Field f = null;
        try {
            f = RenderedBone.class.getDeclaredField("itemStack");
            f.setAccessible(true);
        } catch (NoSuchFieldException ignored) {}
        ITEM_STACK_FIELD = f;
    }

    public static TransformedItemStack getTransform(RenderedBone bone) {
        try {
            if (ITEM_STACK_FIELD != null) {
                return (TransformedItemStack) ITEM_STACK_FIELD.get(bone);
            }
        } catch (IllegalAccessException ignored) {}
        return TransformedItemStack.empty();
    }

    public static AnimationIterator.Type parseLoop(String mode) {
        return switch (mode.toUpperCase()) {
            case "LOOP" -> AnimationIterator.Type.LOOP;
            case "HOLD", "HOLD_ON_LAST" -> AnimationIterator.Type.HOLD_ON_LAST;
            default -> AnimationIterator.Type.PLAY_ONCE;
        };
    }

    public static @Nullable Player bukkit(@NotNull PlatformPlayer player) {
        return player instanceof BukkitPlayer bukkitPlayer ? bukkitPlayer.source() : Bukkit.getPlayer(player.uuid());
    }

    public static @Nullable Tracker trackerOf(@NotNull HitBox hitBox) {
        EntityTrackerRegistry registry = hitBox.registry().orElse(null);
        if (registry == null) {
            return SummonedModels.ownerOf(hitBox);
        }
        RenderedBone bone = hitBox.positionSource();
        for (EntityTracker tracker : registry.trackers()) {
            for (RenderedBone candidate : tracker.bones()) {
                if (candidate == bone) {
                    return tracker;
                }
            }
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onClose(@NotNull Tracker tracker, @NotNull Consumer<Tracker> handler) {
        BiConsumer listener = (closed, _) -> handler.accept((Tracker) closed);
        tracker.handleCloseEvent(listener);
    }

    public static @NotNull String closeReason(@NotNull CloseTrackerEvent event) {
        if (SummonedModels.isReloading()) {
            return "reload";
        }
        try {
            return ((Enum<?>) CloseTrackerEvent.class.getMethod("reason").invoke(event)).name().toLowerCase(Locale.ROOT);
        } catch (ReflectiveOperationException e) {
            return "remove";
        }
    }

    public static @NotNull List<String> textures(@NotNull ModelRenderer renderer) {
        try {
            Set<?> textures = (Set<?>) ModelRenderer.class.getMethod("textures").invoke(renderer);
            return textures.stream().map(BetterModelUtils::textureName).filter(name -> !name.startsWith("default:")).sorted().toList();
        } catch (ReflectiveOperationException e) {
            return List.of();
        }
    }

    private static String textureName(Object texture) {
        try {
            Class<?> type = texture.getClass();
            return type.getMethod("namespace").invoke(texture) + ":" + type.getMethod("path").invoke(texture);
        } catch (ReflectiveOperationException e) {
            return texture.toString();
        }
    }

    public static void setTexture(@NotNull Mechanism mechanism, @NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull String texture) {
        if (!textures(tracker.renderer()).contains(texture)) {
            mechanism.echoError("Model '" + tracker.name() + "' has no switchable texture '" + texture + "'. Texture variations require BetterModel 3.9.0 or newer.");
            return;
        }
        updateTexture(mechanism, tracker, predicate, "texture", "kr.toxicity.model.api.texture.TextureIdentifier", "of", texture);
    }

    public static void updateTextures(@NotNull Mechanism mechanism, @NotNull Tracker tracker, @NotNull BonePredicate predicate, @NotNull String command) {
        updateTexture(mechanism, tracker, predicate, "updateTexture", "kr.toxicity.model.api.texture.TextureUpdateCommand", "valueOf", command);
    }

    private static void updateTexture(Mechanism mechanism, Tracker tracker, BonePredicate predicate, String action, String type, String factory, String value) {
        try {
            Class<?> argument = Class.forName(type, true, TrackerUpdateAction.class.getClassLoader());
            Object input = argument.getMethod(factory, String.class).invoke(null, value);
            BoneValues.update(tracker, predicate, (TrackerUpdateAction) TrackerUpdateAction.class.getMethod(action, argument).invoke(null, input));
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            mechanism.echoError("Texture variations require BetterModel 3.9.0 or newer.");
        } catch (InvocationTargetException e) {
            mechanism.echoError("Invalid texture input '" + value + "'.");
        } catch (IllegalAccessException e) {
            Debug.echoError(e);
        }
    }


    public static void changeSkin(@NotNull Tracker tracker, @NotNull ObjectTag object) {
        changeSkin(tracker, object, null);
    }

    public static void changeSkin(@NotNull Tracker tracker, @NotNull ObjectTag object, @Nullable RenderedBone bone) {
        ModelProfile.Uncompleted uncompleted;
        String input = object.toString().trim();
        PlayerTag player = object instanceof PlayerTag playerTag ? playerTag : input.startsWith("p@") ? PlayerTag.valueOf(input, CoreUtilities.noDebugContext) : null;

        if (player != null) {
            Player online = player.getPlayerEntity();
            uncompleted = online != null ? ModelProfile.of(BukkitAdapter.adapt(online)).asUncompleted() : ModelProfile.of(player.getUUID());
        } else {
            try {
                uncompleted = ModelProfile.of(UUID.fromString(input));
            } catch (IllegalArgumentException ignored) {
                uncompleted = fromSkinBlob(input);
            }
        }

        if (uncompleted == null) {
            Debug.echoError("Cannot change the skin of the model: the input must be a PlayerTag, a UUID or a skin blob.");
            return;
        }

        CompletableFuture<SkinData> future = loadSkin(uncompleted);
        if (future.isDone()) {
            changeSkinWithProfile(tracker, future.join(), bone);
        } else {
            future.thenAccept(skin -> {
                Bukkit.getScheduler().runTask(DenizenUtilities.getInstance(), () -> changeSkinWithProfile(tracker, skin, bone));
            });
        }
    }

    private static CompletableFuture<SkinData> loadSkin(@NotNull ModelProfile.Uncompleted uncompleted) {
        SkinManager manager = BetterModel.platform().skinManager();
        return manager.complete(uncompleted).thenCompose(skin -> skin != manager.fallback()
                ? CompletableFuture.completedFuture(skin)
                : uncompleted.complete().handle((profile, error) -> error != null || profile.skin().skin() != null ? null : skin));
    }

    public static @Nullable ModelProfile.Uncompleted fromSkinBlob(@NotNull String blob) {
        String texture = blob.contains(";") ? blob.substring(0, blob.indexOf(';')) : blob;
        texture = texture.trim();
        if (texture.isEmpty()) {
            return null;
        }
        try {
            ModelProfileSkin skin = BetterModel.platform().manager(ProfileManager.class).skin(texture);
            UUID id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
            return ModelProfile.of(new ModelProfileInfo(id, null), skin).asUncompleted();
        } catch (Exception e) {
            return null;
        }
    }

    private static void changeSkinWithProfile(@NotNull Tracker tracker, @Nullable SkinData skinData, RenderedBone bone) {
        if (tracker.isClosed()) {
            return;
        }
        if (skinData == null) {
            Debug.echoError("Cannot change the skin of the model: BetterModel failed to load the skin image.");
            return;
        }

        RenderSource<?> source = tracker.getPipeline().getSource();
        BoneRenderContext boneRenderContext = new BoneRenderContext(source, skinData);

        Iterable<RenderedBone> bonesToUpdate = (bone != null) ? bone.flattenBones() : tracker.bones();

        for (RenderedBone targetBone : bonesToUpdate) {
            updateBoneSkinData(targetBone, boneRenderContext);
        }

        tracker.forceUpdate(true);
    }

    private static void updateBoneSkinData(RenderedBone bone, BoneRenderContext context) {
        TransformedItemStack current = BetterModelUtils.getTransform(bone);
        Vector3f position = current.position();
        Vector3f offset = current.offset();
        Vector3f scale = current.scale();

        bone.updateItem(context);

        TransformedItemStack updated = BetterModelUtils.getTransform(bone);
        updateBone(bone, _ -> new TransformedItemStack(position, offset, scale, updated.itemStack()));
    }

}
