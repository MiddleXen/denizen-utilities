package com.isnsest.denizenutilities.util;

import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.DenizenUtilities;
import org.bukkit.Bukkit;
import org.bukkit.plugin.IllegalPluginAccessException;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

public final class MainThread {

    private MainThread() {
    }

    public static void run(Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            runLater(task);
        }
    }

    public static void runLater(Runnable task) {
        try {
            Bukkit.getScheduler().runTask(DenizenUtilities.getInstance(), task);
        } catch (IllegalPluginAccessException ignored) {
        }
    }

    public static void fire(ScriptEvent event) {
        if (Bukkit.isPrimaryThread()) {
            event.fire();
            return;
        }
        ScriptEvent copy = event.clone();
        runLater(copy::fire);
    }

    public static ScriptEvent fireAndWait(ScriptEvent event) {
        if (Bukkit.isPrimaryThread()) {
            return event.fire();
        }
        try {
            return Bukkit.getScheduler().callSyncMethod(DenizenUtilities.getInstance(), event::fire).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException e) {
            Debug.echoError(e.getCause());
            return null;
        } catch (CancellationException | IllegalPluginAccessException e) {
            return null;
        }
    }
}
