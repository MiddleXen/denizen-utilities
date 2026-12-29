package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.tags.TagContext;
import com.denizenscript.denizencore.utilities.CoreUtilities;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.DenizenUtilities;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

final class SummonedModelStorage {

    private static final String FILE_NAME = "summoned_models.yml";
    private static final Object LOCK = new Object();
    private static final AtomicInteger REVISION = new AtomicInteger();

    private static int written;

    private SummonedModelStorage() {}

    static Map<UUID, SummonedModels.Saved> load() {
        Map<UUID, SummonedModels.Saved> models = new HashMap<>();
        File file = file().toFile();
        if (!file.isFile()) {
            return models;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        TagContext context = CoreUtilities.basicContext;
        for (String key : config.getKeys(false)) {
            ConfigurationSection section = config.getConfigurationSection(key);
            try {
                MapTag mechanisms = section.contains("mechanisms") ? MapTag.valueOf(section.getString("mechanisms"), context) : new MapTag();
                SummonedModels.Setup setup = new SummonedModels.Setup(mechanisms, context, section.getBoolean("hitboxes"), true);
                Vector position = new Vector(section.getDouble("x"), section.getDouble("y"), section.getDouble("z"));
                models.put(UUID.fromString(key), new SummonedModels.Saved(section.getString("model"), section.getString("world"), position,
                        (float) section.getDouble("yaw"), (float) section.getDouble("pitch"), setup));
            } catch (RuntimeException e) {
                Debug.echoError("Cannot load the summoned model '" + key + "' from " + FILE_NAME + ":");
                Debug.echoError(e);
            }
        }
        return models;
    }

    static void save(Map<UUID, SummonedModels.Saved> models, boolean now) {
        YamlConfiguration config = new YamlConfiguration();
        models.forEach((id, saved) -> {
            ConfigurationSection section = config.createSection(id.toString());
            section.set("model", saved.model());
            section.set("world", saved.world());
            section.set("x", saved.position().getX());
            section.set("y", saved.position().getY());
            section.set("z", saved.position().getZ());
            section.set("yaw", saved.yaw());
            section.set("pitch", saved.pitch());
            section.set("hitboxes", saved.setup().hitboxes());
            if (!saved.setup().mechanisms().isEmpty()) {
                section.set("mechanisms", saved.setup().mechanisms().savable());
            }
        });
        String text = config.saveToString();
        int revision = REVISION.incrementAndGet();
        if (now) {
            write(text, revision);
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(DenizenUtilities.getInstance(), () -> write(text, revision));
        }
    }

    private static void write(String text, int revision) {
        synchronized (LOCK) {
            if (revision < written) {
                return;
            }
            written = revision;
            try {
                Path file = file();
                Path temporary = file.resolveSibling(FILE_NAME + ".tmp");
                Files.createDirectories(file.getParent());
                Files.writeString(temporary, text);
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Debug.echoError("Cannot save the summoned models:");
                Debug.echoError(e);
            }
        }
    }

    private static Path file() {
        return DenizenUtilities.getInstance().getDataFolder().toPath().resolve(FILE_NAME);
    }
}
