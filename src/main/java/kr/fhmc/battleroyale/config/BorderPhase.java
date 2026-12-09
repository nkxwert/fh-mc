package kr.fhmc.battleroyale.config;

/**
 * 자기장 축소 단계 하나.
 *
 * @param waitSeconds   축소를 시작하기 전 멈춰 있는 시간(초)
 * @param targetSize    이 단계가 끝났을 때의 자기장 크기(한 변 길이)
 * @param shrinkSeconds 축소에 걸리는 시간(초)
 */
public record BorderPhase(int waitSeconds, double targetSize, int shrinkSeconds) {

    public BorderPhase {
        if (waitSeconds < 0 || shrinkSeconds < 0) {
            throw new IllegalArgumentException("시간은 0 이상이어야 합니다.");
        }
        if (targetSize < 1) {
            throw new IllegalArgumentException("자기장 크기는 1 이상이어야 합니다.");
        }
    }
}
