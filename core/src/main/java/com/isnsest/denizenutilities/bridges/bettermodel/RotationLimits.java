package com.isnsest.denizenutilities.bridges.bettermodel;

import com.denizenscript.denizencore.objects.Mechanism;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.DurationTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.objects.core.MapTag;
import com.denizenscript.denizencore.utilities.text.StringHolder;
import kr.toxicity.model.api.tracker.EntityBodyRotator;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;

public final class RotationLimits {

    private static final Set<String> KEYS = Set.of("max_head", "min_head", "max_body", "min_body", "stable", "delay", "duration", "player_mode");
    private static final Set<String> DURATIONS = Set.of("delay", "duration");

    private RotationLimits() {}

    public static boolean apply(@NotNull Mechanism mechanism, @NotNull EntityBodyRotator rotator, @NotNull MapTag input) {
        for (Map.Entry<StringHolder, ObjectTag> entry : input.entrySet()) {
            String key = entry.getKey().low;
            if (!KEYS.contains(key)) {
                mechanism.echoError("Unknown rotation limit '" + key + "'.");
                return false;
            }
            ElementTag value = entry.getValue().asElement();
            boolean valid = DURATIONS.contains(key) ? duration(mechanism, entry.getValue()) != null : key.equals("player_mode") ? value.isBoolean() : value.isFloat();
            if (!valid) {
                mechanism.echoError("Invalid value '" + value + "' for the rotation limit '" + key + "'.");
                return false;
            }
        }
        rotator.reset();
        rotator.setValue(data -> {
            if (input.containsKey("max_head")) {
                data.setMaxHead(input.getElement("max_head").asFloat());
            }
            if (input.containsKey("min_head")) {
                data.setHeadUneven(true);
                data.setMinHead(input.getElement("min_head").asFloat());
            }
            if (input.containsKey("max_body")) {
                data.setMaxBody(input.getElement("max_body").asFloat());
            }
            if (input.containsKey("min_body")) {
                data.setBodyUneven(true);
                data.setMinBody(input.getElement("min_body").asFloat());
            }
            if (input.containsKey("stable")) {
                data.setStable(input.getElement("stable").asFloat());
            }
            if (input.containsKey("delay")) {
                data.setRotationDelay(duration(mechanism, input.getObject("delay")).getTicksAsInt());
            }
            if (input.containsKey("duration")) {
                data.setRotationDuration(duration(mechanism, input.getObject("duration")).getTicksAsInt());
            }
            if (input.containsKey("player_mode")) {
                data.setPlayerMode(input.getElement("player_mode").asBoolean());
            }
        });
        return true;
    }

    private static DurationTag duration(Mechanism mechanism, ObjectTag value) {
        return value.asType(DurationTag.class, mechanism.context);
    }
}
