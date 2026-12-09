package kr.fhmc.battleroyale.gui;

import kr.fhmc.battleroyale.util.TimeFormat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.OptionalInt;

/**
 * 숫자 설정 하나의 범위와 증감 단위(서버 없이 테스트 가능).
 *
 * @param min      최솟값
 * @param max      최댓값
 * @param step     좌/우클릭 한 번에 바뀌는 양
 * @param bigStep  Shift 클릭 한 번에 바뀌는 양
 * @param decimals 소수점 자릿수(0이면 정수)
 * @param time     true면 초 단위 시간으로 표시·입력
 */
public record NumberSpec(double min, double max, double step, double bigStep, int decimals, boolean time) {

    public static NumberSpec integer(int min, int max, int step, int bigStep) {
        return new NumberSpec(min, max, step, bigStep, 0, false);
    }

    public static NumberSpec seconds(int min, int max, int step, int bigStep) {
        return new NumberSpec(min, max, step, bigStep, 0, true);
    }

    public static NumberSpec decimal(double min, double max, double step, double bigStep, int decimals) {
        return new NumberSpec(min, max, step, bigStep, decimals, false);
    }

    /** 클릭에 따라 바뀐 값(범위 안으로 제한) */
    public double adjust(double current, Adjust adjust) {
        double next = switch (adjust) {
            case INCREASE -> current + step;
            case DECREASE -> current - step;
            case INCREASE_BIG -> current + bigStep;
            case DECREASE_BIG -> current - bigStep;
            default -> current;
        };
        return clamp(round(next));
    }

    /**
     * 채팅 입력을 값으로 바꿉니다.
     *
     * @throws IllegalArgumentException 형식이 틀리거나 범위를 벗어나면(한국어 메시지 포함)
     */
    public double parse(String input) {
        double value;
        if (time) {
            OptionalInt seconds = TimeInput.parse(input);
            if (seconds.isEmpty()) {
                throw new IllegalArgumentException("시간 형식이 올바르지 않습니다. 예: 900, 15분, 1:30, 1분 30초");
            }
            value = seconds.getAsInt();
        } else {
            try {
                value = Double.parseDouble(input.trim().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("숫자를 입력해 주세요.");
            }
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new IllegalArgumentException("숫자를 입력해 주세요.");
            }
        }
        value = round(value);
        if (value < min || value > max) {
            throw new IllegalArgumentException("범위를 벗어났습니다. (" + format(min) + " ~ " + format(max) + ")");
        }
        return value;
    }

    /** 사람이 읽기 좋은 표시 */
    public String format(double value) {
        if (time) {
            return TimeFormat.korean((int) Math.round(value));
        }
        if (decimals == 0) {
            return String.valueOf(Math.round(value));
        }
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).doubleValue();
    }

    private double clamp(double value) {
        return Math.max(min, Math.min(max, value));
    }
}
