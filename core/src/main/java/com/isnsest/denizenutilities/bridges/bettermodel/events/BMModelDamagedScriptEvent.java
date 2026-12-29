package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.objects.EntityTag;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.bridges.bettermodel.BetterModelUtils;
import kr.toxicity.model.api.event.hitbox.HitBoxDamagedEvent;
import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.entity.Player;

public class BMModelDamagedScriptEvent extends BMModelScriptEvent {

    // <--[event]
    // @Events
    // bm model damaged
    //
    // @Switch name:<name> to only run the event if the BetterModel model name matches the given matcher.
    // @Switch bone:<bone> to only run the event if the name of the bone that was hit matches the given matcher.
    //
    // @Group denizen-utilities
    //
    // @Cancellable true
    //
    // @Triggers when a hitbox of a BetterModel model takes damage.
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Context
    // <context.model> returns the BMActiveModelTag that was hit.
    // <context.bone> returns the BMBoneTag that was hit.
    // <context.entity> returns the EntityTag the model is attached to, if any.
    // <context.damage> returns the amount of damage.
    // <context.damager> returns the EntityTag that caused the damage, if any.
    // <context.projectile> returns the EntityTag of the projectile that hit the model, if any.
    //
    // @Determine
    // ElementTag(Decimal) to change the amount of damage.
    //
    // @Player When the damager is a player.
    // -->

    public float damage;
    public EntityTag damager;
    public EntityTag projectile;

    public BMModelDamagedScriptEvent() {
        registerCouldMatcher("bm model damaged");
        registerSwitches("bone");
        this.<BMModelDamagedScriptEvent, ElementTag>registerOptionalDetermination(null, ElementTag.class, (event, _, value) -> {
            if (value.isFloat()) {
                event.damage = value.asFloat();
                return true;
            }
            return false;
        });
    }

    @Override
    protected void subscribe() {
        listen(HitBoxDamagedEvent.class, hit -> {
            Tracker tracker = BetterModelUtils.trackerOf(hit.getHitBox());
            if (tracker == null) {
                return;
            }
            PlatformEntity causing = hit.getSource().getCausingEntity();
            PlatformEntity direct = hit.getSource().getDirectEntity();
            EntityTag damager = entityTag(causing);
            BMModelDamagedScriptEvent event = create(BMModelDamagedScriptEvent.class, tracker, hit.getHitBox().positionSource(),
                    damager != null && damager.getBukkitEntity() instanceof Player player ? player : null);
            event.damage = hit.getDamage();
            event.damager = damager;
            event.projectile = direct == null || causing != null && direct.uuid().equals(causing.uuid()) ? null : entityTag(direct);
            BMModelDamagedScriptEvent result = fireNow(BMModelDamagedScriptEvent.class, event);
            if (result.cancelled) {
                hit.setCancelled(true);
            } else if (result.damage != event.damage) {
                hit.setDamage(result.damage);
            }
        });
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "bone", bone.name().name())) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "damage" -> new ElementTag(damage);
            case "damager" -> damager;
            case "projectile" -> projectile;
            default -> super.getContext(name);
        };
    }
}
