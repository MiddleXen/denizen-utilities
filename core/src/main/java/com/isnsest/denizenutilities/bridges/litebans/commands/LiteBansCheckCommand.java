package com.isnsest.denizenutilities.bridges.litebans.commands;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.Utilities;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptEntry;
import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.scripts.commands.Holdable;
import com.denizenscript.denizencore.scripts.commands.generator.*;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.litebans.LiteBansUtils;
import litebans.api.Database;
import litebans.api.Entry;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.UUID;

public class LiteBansCheckCommand extends AbstractCommand implements Holdable {

    public LiteBansCheckCommand() {
        setName("litebanscheck");
        setSyntax("litebanscheck (ip:<address>) (type:{ban}/mute/warn/kick) (server:<scope>)");
        setRequiredArguments(0, 3);
        isProcedural = false;
        autoCompile();
    }

    // <--[command]
    // @Name litebanscheck
    // @Syntax litebanscheck (ip:<address>) (type:{ban}/mute/warn/kick) (server:<scope>)
    // @Required 0
    // @Maximum 3
    // @Short Looks up an active LiteBans punishment of a player.
    // @Group denizen-utilities
    // @Plugin denizen-utilities, LiteBans
    //
    // @Description
    // Looks up an active punishment of the linked player in the LiteBans database. The player may be offline.
    // Specify 'ip' to look up an IP address instead.
    // The type is 'ban' by default, and can be 'mute', 'warn' or 'kick'.
    // By default all servers of the network are checked. Use 'server' to check only one server scope.
    //
    // The command must be ~waited for. Refer to <@link language ~waitable>.
    //
    // @Tags
    // <entry[saveName].punishment> returns a MapTag of the punishment, or null if there is none.
    // The keys are the same as the contexts of <@link event litebans bans player>, for example 'reason', 'executor_name', 'remaining_duration'.
    //
    // @Usage
    // Use to tell a player whether they are muted.
    // - ~litebanscheck type:mute save:mute
    // - if <entry[mute].punishment.exists>:
    //     - narrate "You are muted: <entry[mute].punishment.get[reason]>"
    //
    // @Usage
    // Use to look up another player.
    // - ~litebanscheck player:<[target]> save:ban
    // -->

    public enum Type { BAN, MUTE, WARN, KICK }

    @Override
    public void addCustomTabCompletions(TabCompletionsBuilder tab) {
        tab.addWithPrefix("type:", List.of("ban", "mute", "warn", "kick"));
    }

    public static void autoExecute(ScriptEntry scriptEntry,
                                   @ArgName("ip") @ArgPrefixed @ArgDefaultNull ElementTag ip,
                                   @ArgName("type") @ArgPrefixed @ArgDefaultText("ban") Type type,
                                   @ArgName("server") @ArgPrefixed @ArgDefaultNull ElementTag server) {
        PlayerTag player = ip == null ? Utilities.getEntryPlayer(scriptEntry) : null;
        if (player == null && ip == null) {
            Debug.echoError(scriptEntry, "Must have a linked player or an 'ip:' to look up.");
            scriptEntry.setFinished(true);
            return;
        }
        UUID uuid = player == null ? null : player.getUUID();
        String address = ip == null ? null : ip.asString();
        String scope = server == null ? Database.ANY_SERVER_SCOPE : server.asString();
        Bukkit.getScheduler().runTaskAsynchronously(DenizenUtilities.getInstance(), () -> {
            Entry entry = null;
            Throwable error = null;
            try {
                entry = find(type, uuid, address, scope);
            } catch (Throwable e) {
                error = e;
            }
            Entry found = entry;
            Throwable failure = error;
            Bukkit.getScheduler().runTask(DenizenUtilities.getInstance(), () -> {
                if (failure != null) {
                    Debug.echoError(scriptEntry, "The LiteBans lookup failed:");
                    Debug.echoError(scriptEntry, failure);
                } else if (found != null) {
                    scriptEntry.saveObject("punishment", LiteBansUtils.describe(found));
                }
                scriptEntry.setFinished(true);
            });
        });
    }

    private static Entry find(Type type, UUID uuid, String ip, String server) {
        Database database = Database.get();
        return switch (type) {
            case BAN -> database.getBan(uuid, ip, server);
            case MUTE -> database.getMute(uuid, ip, server);
            case WARN -> database.getWarning(uuid, ip, server);
            case KICK -> database.getKick(uuid, ip, server);
        };
    }
}
