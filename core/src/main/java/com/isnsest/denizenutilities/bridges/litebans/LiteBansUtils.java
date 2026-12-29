package com.isnsest.denizenutilities.bridges.litebans;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.DurationTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import litebans.api.Entry;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public class LiteBansUtils {

    private static final List<String> ENTRY_KEYS = List.of(
            "id", "reason", "uuid", "ip", "executor", "executor_uuid", "executor_name", "removed_by", "removed_by_uuid",
            "removed_by_name", "removal_reason", "server_scope", "server_origin", "duration", "duration_string",
            "remaining_duration", "remaining_duration_string", "random_id", "template_name", "date_start", "date_end",
            "is_permanent", "is_silent", "is_ipban", "is_active");

    private LiteBansUtils() {
    }

    public static PlayerTag getPlayerTag(String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return null;
        }
        try {
            UUID id = UUID.fromString(uuid);
            Player online = Bukkit.getPlayer(id);
            if (online != null) {
                return new PlayerTag(online);
            }
            OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
            return new PlayerTag(offline);
        }
        catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static ScriptEntryData getScriptEntryData(Entry entry) {
        PlayerTag player = getPlayerTag(entry.getUuid());
        return new BukkitScriptEntryData(player, null);
    }

    private static ElementTag textOrNull(String text) {
        return text != null ? new ElementTag(text) : null;
    }

    private static DurationTag durationOrNull(long millis) {
        return millis >= 0 ? new DurationTag(millis / 1000.0) : null;
    }

    public static MapTag describe(Entry entry) {
        MapTag map = new MapTag();
        for (String key : ENTRY_KEYS) {
            ObjectTag value = getEntryContext(key, entry);
            if (value != null) {
                map.putObject(key, value);
            }
        }
        return map;
    }

    public static ObjectTag getEntryContext(String name, Entry entry) {
        return switch (name) {
            case "id" -> new ElementTag(entry.getId());
            case "reason" -> textOrNull(entry.getReason());
            case "uuid" -> textOrNull(entry.getUuid());
            case "ip" -> textOrNull(entry.getIp());
            case "executor" -> getPlayerTag(entry.getExecutorUUID());
            case "executor_uuid" -> textOrNull(entry.getExecutorUUID());
            case "executor_name" -> textOrNull(entry.getExecutorName());
            case "removed_by" -> getPlayerTag(entry.getRemovedByUUID());
            case "removed_by_uuid" -> textOrNull(entry.getRemovedByUUID());
            case "removed_by_name" -> textOrNull(entry.getRemovedByName());
            case "removal_reason" -> textOrNull(entry.getRemovalReason());
            case "server_scope" -> textOrNull(entry.getServerScope());
            case "server_origin" -> textOrNull(entry.getServerOrigin());
            case "duration" -> durationOrNull(entry.getDuration());
            case "duration_string" -> textOrNull(entry.getDurationString());
            case "remaining_duration" -> durationOrNull(entry.getRemainingDuration(System.currentTimeMillis()));
            case "remaining_duration_string" -> textOrNull(entry.getRemainingDurationString(System.currentTimeMillis()));
            case "random_id" -> textOrNull(entry.getRandomID());
            case "template_name" -> textOrNull(entry.getTemplateName());
            case "date_start" -> new ElementTag(entry.getDateStart());
            case "date_end" -> new ElementTag(entry.getDateEnd());
            case "is_permanent" -> new ElementTag(entry.isPermanent());
            case "is_silent" -> new ElementTag(entry.isSilent());
            case "is_ipban" -> new ElementTag(entry.isIpban());
            case "is_active" -> new ElementTag(entry.isActive());
            default -> null;
        };
    }
}
