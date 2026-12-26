package com.vismp.secretplayer;

import java.util.regex.Pattern;

public final class NamePolicy {
    private static final Pattern MINECRAFT_NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private NamePolicy() {}

    public static boolean isValid(String name) {
        return name != null && MINECRAFT_NAME.matcher(name).matches();
    }
}
