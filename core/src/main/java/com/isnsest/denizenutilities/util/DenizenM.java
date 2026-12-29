package com.isnsest.denizenutilities.util;

import com.denizenscript.denizencore.scripts.commands.AbstractCommand;
import com.denizenscript.denizencore.tags.ObjectTagProcessor;
import com.denizenscript.denizencore.tags.TagManager;
import com.denizenscript.denizencore.utilities.debugging.Debug;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class DenizenM {

    private static final MethodHandle SET_ASYNC_SAFE = findSetter();
    private static final Field TYPE_SAFE_TAGS = findField(ObjectTagProcessor.class, "asyncSafeSubTags");
    private static final Field TYPE_MAIN_TAGS = findField(ObjectTagProcessor.class, "mainThreadOnlyTags");
    private static final Field BASE_SAFE_TAGS = findField(TagManager.TagBaseData.class, "asyncSafeSubTags");

    private DenizenM() {
    }

    private static MethodHandle findSetter() {
        try {
            return MethodHandles.publicLookup().findVirtual(AbstractCommand.class, "setAsyncSafe", MethodType.methodType(void.class, boolean.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException e) {
            return null;
        }
    }

    public static void markAsyncSafe(AbstractCommand command) {
        if (SET_ASYNC_SAFE == null) return;
        try {
            SET_ASYNC_SAFE.invokeExact(command, true);
        } catch (Throwable t) {
            Debug.echoError(t);
        }
    }

    public static void markTagsAsyncSafe(ObjectTagProcessor<?> type, String base, String... tags) {
        addTags(TYPE_SAFE_TAGS, type, tags);
        addTags(BASE_SAFE_TAGS, TagManager.baseTags.get(base), tags);
    }

    public static void markTagsMainThreadOnly(ObjectTagProcessor<?> type, String... tags) {
        addTags(TYPE_MAIN_TAGS, type, tags);
    }

    private static void addTags(Field field, Object holder, String... tags) {
        if (field == null || holder == null) return;
        try {
            HashSet<String> names = new HashSet<>(Arrays.asList(tags));
            if (field.get(holder) instanceof Set<?> existing) {
                existing.forEach(name -> names.add((String) name));
            }
            field.set(holder, names);
        } catch (IllegalAccessException e) {
            Debug.echoError(e);
        }
    }
}
