package com.isnsest.denizenutilities.bridges.skinsrestorer;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.util.MainThread;
import net.skinsrestorer.api.PropertyUtils;
import net.skinsrestorer.api.exception.DataRequestException;
import net.skinsrestorer.api.exception.MineSkinException;
import net.skinsrestorer.api.model.MojangProfileTextures;
import net.skinsrestorer.api.property.InputDataResult;
import net.skinsrestorer.api.property.SkinProperty;
import net.skinsrestorer.api.property.SkinVariant;
import net.skinsrestorer.api.storage.PlayerStorage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import static com.isnsest.denizenutilities.bridges.skinsrestorer.SkinsRestorerModule.getAPI;

public class SkinsRestorerUtils {

    private static final long WAIT_MILLIS = 2000;
    private static final long SILENT_WAIT_MILLIS = 50;
    private static final long SILENT_NANOS = TimeUnit.SECONDS.toNanos(30);

    private static final Map<UUID, Object> PENDING = new ConcurrentHashMap<>();

    private static volatile long silentSince = System.nanoTime() - SILENT_NANOS;

    private static <T> CompletableFuture<T> request(Callable<T> request) {
        CompletableFuture<T> future = new CompletableFuture<>();
        Runnable task = () -> {
            try {
                future.complete(request.call());
            } catch (Throwable e) {
                future.completeExceptionally(e);
            }
        };
        if (Bukkit.isPrimaryThread()) {
            Thread.ofVirtual().name("denizen-utilities skin request").start(task);
        } else {
            task.run();
        }
        return future;
    }

    private static boolean isAnswered(CompletableFuture<?> future) {
        if (!Bukkit.isPrimaryThread()) return true;
        boolean silent = System.nanoTime() - silentSince < SILENT_NANOS;
        try {
            future.get(silent ? SILENT_WAIT_MILLIS : WAIT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            if (!silent) silentSince = System.nanoTime();
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException ignored) {
        }
        return true;
    }

    private static <T> T read(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (!(e.getCause() instanceof DataRequestException || e.getCause() instanceof MineSkinException)) throw e;
            Debug.echoError("Failed to fetch skin: " + e.getCause().getMessage());
            return null;
        }
    }

    private static <T> T fetch(Callable<T> request) {
        CompletableFuture<T> future = request(request);
        if (isAnswered(future)) return read(future);
        Debug.echoError("Failed to fetch skin: there is no answer yet, the skin server is too slow.");
        return null;
    }

    private static <T> void fetchAndApply(Player player, Callable<T> request, Consumer<T> apply) {
        UUID uuid = player.getUniqueId();
        Object token = new Object();
        PENDING.put(uuid, token);
        CompletableFuture<T> future = request(request);
        if (isAnswered(future)) {
            PENDING.remove(uuid, token);
            apply.accept(read(future));
            return;
        }
        future.whenComplete((_, _) -> MainThread.runLater(() -> {
            if (PENDING.remove(uuid, token) && player.isOnline()) {
                apply.accept(read(future));
            }
        }));
    }

    private static InputDataResult findSkin(String skinName) throws DataRequestException, MineSkinException {
        return getAPI().getSkinStorage().findOrCreateSkinData(skinName).orElse(null);
    }

    private static SkinProperty generateSkin(String url) throws DataRequestException, MineSkinException {
        return getAPI().getMineSkinAPI().genSkin(url, SkinVariant.CLASSIC).getProperty();
    }

    public static InputDataResult getSkinByName(String skinName) {
        return fetch(() -> findSkin(skinName));
    }

    public static SkinProperty getSkinFromUrl(String url) {
        return fetch(() -> generateSkin(url));
    }

    public static void setSkinByName(Player player, String skinName) {
        fetchAndApply(player, () -> findSkin(skinName), result -> {
            if (result == null) {
                Debug.echoError("Skin '" + skinName + "' was not found.");
                return;
            }
            getAPI().getPlayerStorage().setSkinIdOfPlayer(player.getUniqueId(), result.getIdentifier());
            getAPI().getSkinApplier(Player.class).applySkin(player, result.getProperty());
        });
    }

    public static void setSkinFromUrl(Player player, String url) {
        fetchAndApply(player, () -> generateSkin(url), skinProperty -> {
            if (skinProperty == null) return;
            getAPI().getSkinApplier(Player.class).applySkin(player, skinProperty);
        });
    }

    public static void setSkinByTexture(Player player, String texture) {
        SkinProperty skinProperty = parseTexture(texture);
        if (skinProperty == null) return;
        PENDING.remove(player.getUniqueId());
        getAPI().getSkinApplier(Player.class).applySkin(player, skinProperty);
    }

    public static SkinProperty parseTexture(String texture) {
        String[] data = texture.split(";");
        if (data.length < 2 || data[0].isEmpty()) {
            Debug.echoError("Invalid skin texture '" + texture + "', must be in the format 'value;signature'.");
            return null;
        }
        return SkinProperty.of(data[0], data[1]);
    }

    public static SkinProperty getPlayerSkin(Player player) {
        return getPlayerSkin(player.getUniqueId(), player.getName());
    }

    public static SkinProperty getPlayerSkin(UUID uuid, String name) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            for (ProfileProperty property : player.getPlayerProfile().getProperties()) {
                if (property.getName().equals(SkinProperty.TEXTURES_NAME) && !property.getValue().isEmpty()) {
                    return SkinProperty.of(property.getValue(), property.getSignature() == null ? "" : property.getSignature());
                }
            }
        }
        PlayerStorage playerStorage = getAPI().getPlayerStorage();
        return playerStorage.getSkinOfPlayer(uuid)
                .orElseGet(() -> fetch(() -> playerStorage.getSkinForPlayer(uuid, name).orElse(null)));
    }

    public static String getTextureUrl(SkinProperty skinProperty) {
        try {
            MojangProfileTextures textures = PropertyUtils.getSkinProfileData(skinProperty).getTextures();
            return textures == null || textures.getSKIN() == null ? null : textures.getSKIN().getUrl();
        } catch (RuntimeException e) {
            return null;
        }
    }

}
