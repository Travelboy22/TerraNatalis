package dev.travelboy.terranatalis.spawn;

import org.jetbrains.annotations.Nullable;

/**
 * The option picked on the Create World screen, handed to the integrated server that creates the world
 * (both run in the same game). Taken once, when the new world's spawn is placed; cleared when a server stops.
 * A dedicated server never gets one and uses the config's default option.
 */
public final class PendingChoice {
    private static volatile String optionId;

    private PendingChoice() {}

    public static void set(@Nullable String id) {
        optionId = id;
    }

    @Nullable
    public static String take() {
        String id = optionId;
        optionId = null;
        return id;
    }

    public static void clear() {
        optionId = null;
    }
}
