package com.starsleap.townmarket.api;

import java.io.InputStream;
import java.util.Objects;
import java.util.function.Supplier;

/** Version 1 of the optional Friend content entry point. Call only during mod construction. */
public final class FriendExtension {
    private FriendExtension() {}

    public record Content(Supplier<InputStream> defaults, Supplier<InputStream> story) {
        public Content {
            Objects.requireNonNull(defaults, "defaults");
            Objects.requireNonNull(story, "story");
        }
    }

    private static volatile Content content;

    public static synchronized void register(int apiVersion, Content addon) {
        if (apiVersion != 1) throw new IllegalArgumentException("Unsupported Friend API version: " + apiVersion);
        if (content != null) throw new IllegalStateException("Friend content is already registered");
        content = Objects.requireNonNull(addon, "addon");
    }

    public static Content content() { return content; }
}
