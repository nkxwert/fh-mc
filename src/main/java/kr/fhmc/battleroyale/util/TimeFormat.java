package kr.fhmc.battleroyale.util;

/** 초 단위 시간을 보기 좋은 문자열로 바꿉니다. */
public final class TimeFormat {

    private TimeFormat() {
    }

    /** 예: 754 → "12:34", 3725 → "1:02:05" */
    public static String clock(int seconds) {
        int s = Math.max(0, seconds);
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int sec = s % 60;
        if (h > 0) {
            return String.format("%d:%02d:%02d", h, m, sec);
        }
        return String.format("%02d:%02d", m, sec);
    }

    /** 예: 90 → "1분 30초", 300 → "5분", 45 → "45초" */
    public static String korean(int seconds) {
        int s = Math.max(0, seconds);
        int m = s / 60;
        int sec = s % 60;
        if (m == 0) {
            return sec + "초";
        }
        if (sec == 0) {
            return m + "분";
        }
        return m + "분 " + sec + "초";
    }
}
