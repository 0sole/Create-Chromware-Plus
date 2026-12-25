package com.chromewareplus.spark;

import java.util.Locale;

/**
 * Curated, 100% native Create: Chromeware cyberpsychosis & perceptual-glitch events (13 total).
 * ZERO chat spam, ZERO fake 2D HUD boxes, ZERO untextured shadow boxes, ZERO vanilla gimmick sounds.
 */
public enum SparkEventType {
    BETRAYAL_SPARK(0, "betrayal_spark"),
    CHROME_REFLEX(1, "chrome_reflex"),
    DECEPTIVE_HUD(2, "deceptive_hud"),
    MICRO_BLACKOUT(3, "micro_blackout"),
    PHANTOM_ECHO(4, "phantom_echo"),
    UNCANNY_STARE(5, "uncanny_stare"),
    PERIPHERAL_SHADOW(6, "peripheral_shadow"),
    OPTIC_FALSE_HOSTILES(7, "optic_false_hostiles"),
    MOTOR_TREMOR_LOCK(8, "motor_tremor_lock"),
    PHANTOM_WOUND(10, "phantom_wound"),
    HOTBAR_HIJACK(11, "hotbar_hijack"),
    BLIND_SPOT_BREACH(14, "blind_spot_breach"),
    PHANTOM_HOLOCALL(15, "phantom_holocall");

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

    public boolean isSevere() {
        return this == BETRAYAL_SPARK
                || this == MICRO_BLACKOUT
                || this == PERIPHERAL_SHADOW
                || this == MOTOR_TREMOR_LOCK
                || this == UNCANNY_STARE
                || this == PHANTOM_HOLOCALL;
    }

    public static SparkEventType byId(int id) {
        for (SparkEventType type : values()) {
            if (type.id == id) {
                return type;
            }
        }
        return PHANTOM_ECHO;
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
