package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMBoneTag;
import com.isnsest.denizenutilities.util.MainThread;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitEntity;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.event.hitbox.HitBoxInteractAtEvent;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;

import java.util.UUID;

public class BMModelInteractScriptEvent extends ScriptEvent implements Listener {

    // <--[event]
    // @Events
    // bm player model interact
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Cancellable true
    //
    // @Triggers when a player right-clicks a hitbox of a BetterModel model. For hits, see <@link event bm model damaged>.
    // If cancelled, the click does not reach the entity behind the model. To keep a player off a seat, cancel <@link event bm model mounted> instead.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that was interacted with.
    // <context.bone> returns the BMBoneTag that was interacted with.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.hand> returns the hand used to interact: MAIN_HAND or OFF_HAND.
    //
    // @Player Always.
    // -->

    private static UUID rejectedPlayer;
    private static UUID rejectedEntity;
    private static int rejectedTick;

    private ModelEventListener subscription;

    public HitBoxInteractAtEvent event;
    public BMActiveModelTag model;

    public BMModelInteractScriptEvent() {
        registerCouldMatcher("bm player model interact");
        registerSwitches("name");
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (model == null || !runGenericSwitchCheck(path, "name", model.getModelTracker().name())) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ScriptEntryData getScriptEntryData() {
        Player player = (Player) ((BukkitEntity) event.getWho()).source();
        return new BukkitScriptEntryData(new PlayerTag(player), null);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "model" -> model;
            case "bone" -> model == null ? null : new BMBoneTag(model.getModelTracker(), event.getHitBox().positionSource());
            case "entity" -> model == null ? null : model.getSourceEntity();
            case "hand" -> new ElementTag(event.getHand().name());
            default -> super.getContext(name);
        };
    }

    @Override
    public void init() {
        if (subscription == null) {
            subscription = BetterModel.eventBus().subscribe(BetterModelBukkit.platform(), HitBoxInteractAtEvent.class, event -> {
                BMModelInteractScriptEvent copy = (BMModelInteractScriptEvent) clone();
                copy.event = event;

                Tracker tracker = BetterModelUtils.trackerOf(event.getHitBox());
                if (tracker == null) {
                    return;
                }
                copy.model = new BMActiveModelTag(tracker);

                if (!Bukkit.isPrimaryThread()) {
                    MainThread.fire(copy);
                } else if (copy.fire().cancelled) {
                    event.setCancelled(true);
                    rejectedPlayer = event.getWho().uuid();
                    rejectedEntity = event.getHitBox().source().uuid();
                    rejectedTick = Bukkit.getCurrentTick();
                }
            });
            Bukkit.getPluginManager().registerEvents(this, DenizenUtilities.getInstance());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (rejectedEntity != null && Bukkit.getCurrentTick() - rejectedTick <= 1
                && event.getRightClicked().getUniqueId().equals(rejectedEntity) && event.getPlayer().getUniqueId().equals(rejectedPlayer)) {
            event.setCancelled(true);
        }
    }

    @Override
    public void destroy() {
        if (subscription != null) {
            subscription.unregister();
            subscription = null;
            HandlerList.unregisterAll(this);
        }
    }
}
