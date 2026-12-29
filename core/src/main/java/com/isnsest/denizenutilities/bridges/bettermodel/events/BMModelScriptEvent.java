package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.events.BukkitScriptEvent;
import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMBoneTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitEntity;
import kr.toxicity.model.api.event.ModelEvent;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public abstract class BMModelScriptEvent extends BukkitScriptEvent {

    private final List<ModelEventListener> subscriptions = new ArrayList<>();

    public BMActiveModelTag model;
    public RenderedBone bone;
    public Player player;

    protected BMModelScriptEvent() {
        registerSwitches("name");
    }

    protected abstract void subscribe();

    protected final <T extends ModelEvent> void listen(Class<T> type, Consumer<T> handler) {
        subscriptions.add(BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), type, handler));
    }

    protected final <T extends BMModelScriptEvent> T create(Class<T> type, Tracker tracker, RenderedBone bone, Player player) {
        T event = type.cast(clone());
        event.model = new BMActiveModelTag(tracker);
        event.bone = bone;
        event.player = player;
        return event;
    }

    protected final <T extends BMModelScriptEvent> T fireNow(Class<T> type, T event) {
        if (Bukkit.isPrimaryThread()) {
            ScriptEvent result = event.fire();
            return type.cast(result);
        }
        MainThread.fire(event);
        return event;
    }

    protected static EntityTag entityTag(PlatformEntity entity) {
        return entity instanceof BukkitEntity bukkitEntity ? new EntityTag(bukkitEntity.source()) : null;
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "name", model.getModelTracker().name())) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ScriptEntryData getScriptEntryData() {
        return new BukkitScriptEntryData(player == null ? null : new PlayerTag(player), null);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "model" -> model;
            case "entity" -> model.getSourceEntity();
            case "bone" -> bone == null ? null : new BMBoneTag(model.getModelTracker(), bone);
            default -> super.getContext(name);
        };
    }

    @Override
    public void init() {
        if (subscriptions.isEmpty()) {
            subscribe();
        }
    }

    @Override
    public void destroy() {
        subscriptions.forEach(ModelEventListener::unregister);
        subscriptions.clear();
    }
}
