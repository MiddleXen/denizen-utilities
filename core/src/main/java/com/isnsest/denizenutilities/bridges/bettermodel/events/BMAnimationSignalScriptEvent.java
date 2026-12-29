package com.isnsest.denizenutilities.bridges.bettermodel.events;

import com.denizenscript.denizen.events.BukkitScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.isnsest.denizenutilities.bridges.bettermodel.objects.BMActiveModelTag;
import kr.toxicity.model.api.script.ScriptBuilder;

public class BMAnimationSignalScriptEvent extends BukkitScriptEvent {

    // <--[event]
    // @Events
    // bm animation signal
    //
    // @Group denizen-utilities
    //
    // @Plugin denizen-utilities, BetterModel
    //
    // @Switch name:<name> to only run the event if the signal name matches the given matcher.
    //
    // @Triggers when a BetterModel animation reaches a script with the 'denizen:' prefix. See <@link language BetterModel Animation Scripts>.
    //
    // @Context
    // <context.name> returns the name of the signal (the argument provided after 'denizen:').
    // <context.model> returns the BMActiveModelTag that triggered this signal.
    // <context.(key)> returns the value of any metadata key defined in the Blockbench script braces {}.
    //
    // @Example
    // # Hurt everyone near the model when its animation reaches the keyframe 'denizen:strike{damage=5}'.
    // on bm animation signal name:strike:
    // - hurt <context.damage> <context.model.entity.location.find_players_within[3]>
    // -->

    public static BMAnimationSignalScriptEvent instance;

    public BMActiveModelTag model;
    public String signal;
    public ScriptBuilder.ScriptMetaData metadata;

    public BMAnimationSignalScriptEvent() {
        instance = this;
        registerCouldMatcher("bm animation signal");
        registerSwitches("name");
    }

    @Override
    public boolean matches(ScriptPath path) {
        if (!runGenericSwitchCheck(path, "name", signal)) {
            return false;
        }
        return super.matches(path);
    }

    @Override
    public ObjectTag getContext(String name) {
        return switch (name) {
            case "name" -> new ElementTag(signal);
            case "model" -> model;
            default -> {
                String value = metadata.asString(name);
                yield value != null ? new ElementTag(value) : null;
            }
        };
    }
}