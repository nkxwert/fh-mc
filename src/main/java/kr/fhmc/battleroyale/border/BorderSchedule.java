package kr.fhmc.battleroyale.border;

import kr.fhmc.battleroyale.config.BorderPhase;

import java.util.List;

/**
 * 자기장 단계 일정을 계산하는 순수 로직(서버 없이 테스트 가능).
 * 킬타임 경과 시간(초)을 넣으면 지금이 몇 번째 단계의 "대기" 또는 "축소" 구간인지 알려줍니다.
 */
public final class BorderSchedule {

    public enum Kind {
        /** 다음 축소를 기다리는 중 */
        WAITING,
        /** 축소 중 */
        SHRINKING,
        /** 모든 단계 종료(최종 크기 유지) */
        FINISHED
    }

    /**
     * 특정 시점의 자기장 상태.
     *
     * @param phaseIndex  단계 번호(0부터). FINISHED면 단계 수와 같습니다.
     * @param kind        구간 종류
     * @param fromSize    이 구간 시작 시 크기
     * @param toSize      이 구간 종료 시 크기
     * @param secondsLeft 이 구간이 끝날 때까지 남은 초
     * @param duration    이 구간 전체 길이(초)
     */
    public record Step(int phaseIndex, Kind kind, double fromSize, double toSize, int secondsLeft, int duration) {

        /** 구간이 바뀌었는지 비교할 때 쓰는 키 */
        public String key() {
            return phaseIndex + ":" + kind;
        }

        /** 이 시점의 예상 크기(축소 중이면 선형 보간) */
        public double currentSize() {
            if (kind != Kind.SHRINKING || duration <= 0) {
                return kind == Kind.SHRINKING ? toSize : fromSize;
            }
            double progress = 1.0 - (double) secondsLeft / duration;
            return fromSize + (toSize - fromSize) * progress;
        }
    }

    private final double startSize;
    private final List<BorderPhase> phases;

    public BorderSchedule(double startSize, List<BorderPhase> phases) {
        this.startSize = startSize;
        this.phases = List.copyOf(phases);
    }

    public double startSize() {
        return startSize;
    }

    public List<BorderPhase> phases() {
        return phases;
    }

    /** 최종 크기(단계가 없으면 시작 크기) */
    public double finalSize() {
        return phases.isEmpty() ? startSize : phases.getLast().targetSize();
    }

    /** 모든 단계가 끝나는 데 걸리는 총 시간(초) */
    public int totalSeconds() {
        int total = 0;
        for (BorderPhase phase : phases) {
            total += phase.waitSeconds() + phase.shrinkSeconds();
        }
        return total;
    }

    /** 킬타임 시작 후 elapsed초가 지난 시점의 상태 */
    public Step stepAt(int elapsed) {
        int t = Math.max(0, elapsed);
        double size = startSize;
        for (int i = 0; i < phases.size(); i++) {
            BorderPhase phase = phases.get(i);
            if (t < phase.waitSeconds()) {
                return new Step(i, Kind.WAITING, size, size, phase.waitSeconds() - t, phase.waitSeconds());
            }
            t -= phase.waitSeconds();
            if (t < phase.shrinkSeconds()) {
                return new Step(i, Kind.SHRINKING, size, phase.targetSize(), phase.shrinkSeconds() - t, phase.shrinkSeconds());
            }
            t -= phase.shrinkSeconds();
            size = phase.targetSize();
        }
        return new Step(phases.size(), Kind.FINISHED, size, size, 0, 0);
    }
}
