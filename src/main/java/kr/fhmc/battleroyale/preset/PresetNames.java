package kr.fhmc.battleroyale.preset;

import java.util.regex.Pattern;

/** 프리셋 이름 검사. 이름이 그대로 파일 이름이 되므로 경로 문자 등은 막습니다. */
public final class PresetNames {

    public static final int MAX_LENGTH = 24;
    private static final Pattern ALLOWED = Pattern.compile("[가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9 _\\-]+");

    private PresetNames() {
    }

    /**
     * 이름을 정리(앞뒤 공백 제거, 연속 공백 하나로)해 돌려줍니다.
     *
     * @throws IllegalArgumentException 쓸 수 없는 이름(메시지는 한국어 안내)
     */
    public static String normalize(String input) {
        String name = input == null ? "" : input.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            throw new IllegalArgumentException("이름이 비어 있습니다.");
        }
        if (name.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("이름은 " + MAX_LENGTH + "자 이하로 정해 주세요.");
        }
        if (!ALLOWED.matcher(name).matches()) {
            throw new IllegalArgumentException("이름에는 한글, 영문, 숫자, 공백, _, - 만 쓸 수 있습니다.");
        }
        return name;
    }
}
