package com.isnsest.denizenutilities.bridges.skinsrestorer.events;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.skinsrestorer.SkinsRestorerModule;
import com.isnsest.denizenutilities.bridges.skinsrestorer.SkinsRestorerUtils;
import com.isnsest.denizenutilities.util.MainThread;
import net.skinsrestorer.api.event.SkinApplyEvent;
import net.skinsrestorer.api.property.InputDataResult;
import net.skinsrestorer.api.property.SkinProperty;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.function.Supplier;

public class PlayerSkinApplyEvent extends ScriptEvent implements Listener {

    // <--[event]
    // @Events
    // player skin apply
    //
    // @Group denizen-utilities
    //
    // @Triggers when SkinsRestorer is about to apply a skin to a player, for example on join or by <@link command skin>.
    //
    // @Context
    // <context.value> returns the Base64 texture value of the skin.
    // <context.signature> returns the signature of the skin.
    //
    // @Cancellable true
    //
    // @Determine
    // "TEXTURE:<value>;<signature>" to set a custom skin by raw data.
    // "NAME:<skin_name>" to set a skin by its name.
    // "URL:<url>" to set a skin from a URL.
    //
    // @Player Always.
    //
    // @Plugin denizen-utilities, SkinsRestorer
    //
    // -->

    public static PlayerSkinApplyEvent instance;

    public SkinApplyEvent event;

    private Supplier<SkinProperty> replacement;

    public PlayerSkinApplyEvent() {
        instance = this;
        registerCouldMatcher("player skin apply");

        this.<PlayerSkinApplyEvent, ObjectTag>registerDetermination("texture", ObjectTag.class, (evt, context, output) -> {
            SkinProperty property = SkinsRestorerUtils.parseTexture(output.toString());
            if (property != null) {
                evt.replacement = null;
                evt.event.setProperty(property);
            }
        });
        this.<PlayerSkinApplyEvent, ObjectTag>registerDetermination("name", ObjectTag.class, (evt, context, output) -> {
            String name = output.toString();
            evt.replacement = () -> {
                InputDataResult result = SkinsRestorerUtils.getSkinByName(name);
                return result != null ? result.getProperty() : null;
            };
        });
        this.<PlayerSkinApplyEvent, ObjectTag>registerDetermination("url", ObjectTag.class, (evt, context, output) -> {
            String url = output.toString();
            evt.replacement = () -> SkinsRestorerUtils.getSkinFromUrl(url);
        });

        SkinsRestorerModule.getAPI()
                .getEventBus()
                .subscribe(DenizenUtilities.getInstance(), SkinApplyEvent.class, event -> {
                    PlayerSkinApplyEvent copy = (PlayerSkinApplyEvent) instance.clone();
                    copy.event = event;
                    copy.cancelled = event.isCancelled();
                    PlayerSkinApplyEvent result = (PlayerSkinApplyEvent) MainThread.fireAndWait(copy);
                    if (result == null) return;
                    event.setCancelled(result.cancelled);
                    if (result.cancelled || result.replacement == null) return;

                    SkinProperty property = result.replacement.get();
                    if (property != null) {
                        event.setProperty(property);
                    }
                });
    }

    @Override
    public ScriptEntryData getScriptEntryData() {
        return new BukkitScriptEntryData(new PlayerTag(event.getPlayer(Player.class)), null);
    }

    @Override
    public ObjectTag getContext(String name) {
        SkinProperty property = event.getProperty();
        return switch (name) {
            case "value" -> new ElementTag(property.getValue());
            case "signature" -> new ElementTag(property.getSignature());
            default -> super.getContext(name);
        };
    }
}
