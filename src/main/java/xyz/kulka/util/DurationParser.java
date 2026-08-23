package xyz.kulka.util;

public final class DurationParser {

    public static final long INFINITE_DURATION = Long.MAX_VALUE;

    private DurationParser() {
    }

    public static long parseToMillis(String input) {
        String normalized = input.trim().toLowerCase();
        if (normalized.isBlank()) {
            throw new IllegalArgumentException("Pusty czas.");
        }

        if (normalized.equals("infinity") || normalized.equals("inf") || normalized.equals("na_zawsze")) {
            return INFINITE_DURATION;
        }

        if (normalized.chars().allMatch(Character::isDigit)) {
            return Long.parseLong(normalized) * 24L * 60L * 60L * 1000L;
        }

        char suffix = normalized.charAt(normalized.length() - 1);
        long value = Long.parseLong(normalized.substring(0, normalized.length() - 1));
        return switch (suffix) {
            case 'd' -> value * 24L * 60L * 60L * 1000L;
            case 'h' -> value * 60L * 60L * 1000L;
            case 'm' -> value * 60L * 1000L;
            default -> throw new IllegalArgumentException("Nieznany format czasu: " + input);
        };
    }

    public static boolean isInfinite(long durationOrExpiry) {
        return durationOrExpiry == INFINITE_DURATION;
    }
}
