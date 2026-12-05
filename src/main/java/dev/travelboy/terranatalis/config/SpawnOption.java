package dev.travelboy.terranatalis.config;

import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * One choice on the Spawn button.
 *
 * @param id           unique id, also used for the lang keys {@code terranatalis.option.<id>}
 * @param mode         {@link Mode#CLIMATE} searches for a spot in the climate ranges, {@link Mode#TFC_DEFAULT} leaves the spawn to TFC
 * @param name         literal display name, or null to use the lang key
 * @param climate      literal climate word shown in brackets, or null to use the lang key
 * @param description  literal tooltip text, or null to use the lang key
 * @param difficulty   easy, normal, hard, extreme, varies, or any other word
 * @param minTemp      lowest yearly average temperature in degrees Celsius, at the spawn's height
 * @param maxTemp      highest yearly average temperature in degrees Celsius
 * @param minRain      lowest yearly rainfall in mm
 * @param maxRain      highest yearly rainfall in mm
 * @param centerX      where the search starts, or null for the world preset's spawn center
 * @param centerZ      where the search starts, or null for the world preset's spawn center
 * @param searchRadius how far from the center to look, in blocks, or null for the global setting
 * @param maxHeightAboveSea highest ground allowed, in blocks above sea level, or null for the global setting
 */
public record SpawnOption(String id, Mode mode, String name, String climate, String description, String difficulty,
                          float minTemp, float maxTemp, float minRain, float maxRain,
                          Integer centerX, Integer centerZ, Integer searchRadius, Integer maxHeightAboveSea) {

    public enum Mode {
        CLIMATE, TFC_DEFAULT;

        public static Mode parse(String s) {
            if (s == null) return CLIMATE;
            return switch (s.toLowerCase(Locale.ROOT)) {
                case "tfc_default", "tfc", "random", "default" -> TFC_DEFAULT;
                default -> CLIMATE;
            };
        }

        public String serialized() {
            return this == TFC_DEFAULT ? "tfc_default" : "climate";
        }
    }

    public boolean usesClimate() {
        return mode == Mode.CLIMATE;
    }

    public boolean tempInRange(float t) {
        return t >= minTemp && t <= maxTemp;
    }

    public boolean rainInRange(float r) {
        return r >= minRain && r <= maxRain;
    }

    public boolean matches(float temp, float rain) {
        return tempInRange(temp) && rainInRange(rain);
    }

    // ---- display ----

    public MutableComponent displayName() {
        return name != null ? Component.literal(name)
            : Component.translatableWithFallback("terranatalis.option." + id, capitalize(id));
    }

    public MutableComponent climateName() {
        return climate != null ? Component.literal(climate)
            : Component.translatableWithFallback("terranatalis.option." + id + ".climate", "");
    }

    public MutableComponent descriptionText() {
        return description != null ? Component.literal(description)
            : Component.translatableWithFallback("terranatalis.option." + id + ".tooltip", "");
    }

    /** "Latium (Temperate, Normal)", the difficulty in its colour. */
    public MutableComponent fullName() {
        MutableComponent climate = climateName();
        MutableComponent inner = climate.getString().isEmpty() ? difficultyName() : climate.append(", ").append(difficultyName());
        return displayName().append(" (").append(inner).append(")");
    }

    public MutableComponent difficultyName() {
        String d = difficulty == null ? "varies" : difficulty.toLowerCase(Locale.ROOT);
        return Component.translatableWithFallback("terranatalis.difficulty." + d, capitalize(d))
            .withStyle(difficultyColor(d));
    }

    public static ChatFormatting difficultyColor(String d) {
        return switch (d) {
            case "easy" -> ChatFormatting.GREEN;
            case "normal" -> ChatFormatting.AQUA;
            case "hard" -> ChatFormatting.GOLD;
            case "extreme" -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
    }

    static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).replace('_', ' ');
    }
}
