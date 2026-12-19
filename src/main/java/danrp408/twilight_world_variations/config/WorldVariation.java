package danrp408.twilight_world_variations.config;

import java.util.Locale;

/**
 * The world generation variant that is applied to the Twilight Forest dimension.
 */
public enum WorldVariation {
    /** Vanilla Twilight Forest generation. Nothing is replaced or modified. */
    NORMAL,
    /** Floating biome islands in the void. */
    SKYLANDS,
    /** One square continent in the middle of an otherwise endless ocean. */
    LIMITED_MAP;

    /**
     * Parses a user supplied value. Returns {@code null} for unknown values so that the caller
     * can warn and fall back to {@link #NORMAL}.
     */
    public static WorldVariation parse(String raw) {
        if (raw == null) {
            return NORMAL;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (value.isEmpty() || "NORMAL".equals(value) || "VANILLA".equals(value) || "OFF".equals(value)) {
            return NORMAL;
        }
        if ("SKYLANDS".equals(value) || "SKYLAND".equals(value) || "SKY".equals(value)
                || "FLOATING_ISLANDS".equals(value)) {
            return SKYLANDS;
        }
        if ("LIMITED_MAP".equals(value) || "LIMITEDMAP".equals(value) || "LIMITED".equals(value)
                || "CONTINENT".equals(value)) {
            return LIMITED_MAP;
        }
        return null;
    }
}
