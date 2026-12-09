package kr.fhmc.battleroyale.gui;

import java.util.Locale;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 채팅으로 입력한 시간을 초로 바꿉니다.
 * 허용 형식: "900", "15분", "15m", "1:30", "1분 30초", "90초", "90s", "1시간 5분", "1h"
 */
public final class TimeInput {

    private static final Pattern CLOCK = Pattern.compile("(\\d+):(\\d{1,2})");
    private static final Pattern UNITS = Pattern.compile(
            "(?:(\\d+)\\s*(?:시간|h))?\\s*(?:(\\d+)\\s*(?:분|m))?\\s*(?:(\\d+)\\s*(?:초|s))?");

    private TimeInput() {
    }

    public static OptionalInt parse(String input) {
        if (input == null) {
            return OptionalInt.empty();
        }
        String s = input.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return OptionalInt.empty();
        }
        try {
            if (s.matches("\\d+")) {
                return OptionalInt.of(Integer.parseInt(s));
            }
            Matcher clock = CLOCK.matcher(s);
            if (clock.matches()) {
                int sec = Integer.parseInt(clock.group(2));
                if (sec >= 60) {
                    return OptionalInt.empty();
                }
                return OptionalInt.of(Integer.parseInt(clock.group(1)) * 60 + sec);
            }
            Matcher units = UNITS.matcher(s);
            if (units.matches() && (units.group(1) != null || units.group(2) != null || units.group(3) != null)) {
                long total = 0;
                if (units.group(1) != null) total += Long.parseLong(units.group(1)) * 3600;
                if (units.group(2) != null) total += Long.parseLong(units.group(2)) * 60;
                if (units.group(3) != null) total += Long.parseLong(units.group(3));
                return total > Integer.MAX_VALUE ? OptionalInt.empty() : OptionalInt.of((int) total);
            }
        } catch (NumberFormatException e) {
            // 너무 큰 숫자 등
        }
        return OptionalInt.empty();
    }
}
