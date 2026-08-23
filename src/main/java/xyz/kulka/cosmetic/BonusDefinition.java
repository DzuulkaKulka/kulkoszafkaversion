package xyz.kulka.cosmetic;

import java.util.Map;

public record BonusDefinition(BonusType type, double value, Map<String, Object> settings) {

    public BonusDefinition(BonusType type, double value) {
        this(type, value, Map.of());
    }

    public boolean has(String key) {
        return this.settings.containsKey(key);
    }

    public String getString(String key, String fallback) {
        Object raw = this.settings.get(key);
        return raw == null ? fallback : String.valueOf(raw);
    }

    public int getInt(String key, int fallback) {
        Object raw = this.settings.get(key);
        if (raw instanceof Number number) {
            return number.intValue();
        }
        if (raw instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public double getDouble(String key, double fallback) {
        Object raw = this.settings.get(key);
        if (raw instanceof Number number) {
            return number.doubleValue();
        }
        if (raw instanceof String text) {
            try {
                return Double.parseDouble(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public boolean getBoolean(String key, boolean fallback) {
        Object raw = this.settings.get(key);
        if (raw instanceof Boolean bool) {
            return bool;
        }
        if (raw instanceof String text) {
            return Boolean.parseBoolean(text.trim());
        }
        return fallback;
    }
}
