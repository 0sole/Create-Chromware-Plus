package com.chromewareplus.spark;

import java.util.Locale;

public enum SparkEventType {
    BETRAYAL_SPARK(0, "betrayal_spark"),
    PHANTOM_CREEPER(1, "phantom_creeper"),
    HUD_GLITCH(2, "hud_glitch"),
    INVOLUNTARY_DRAW(3, "involuntary_draw"),
    PHANTOM_WHISPER(4, "phantom_whisper");

    private final int id;
    private final String name;

    SparkEventType(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int id() {
        return id;
    }

    public String serializedName() {
        return name;
    }

    public static SparkEventType byId(int id) {
        for (SparkEventType type : values()) {
            if (type.id == id) {
                return type;
            }
        }
        return HUD_GLITCH;
    }

    public static SparkEventType byName(String input) {
        String norm = input.toLowerCase(Locale.ROOT);
        for (SparkEventType type : values()) {
            if (type.name.equals(norm)) {
                return type;
            }
        }
        return null;
    }
}
