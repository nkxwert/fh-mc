package kr.fhmc.battleroyale.border;

import kr.fhmc.battleroyale.config.BorderPhase;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BorderScheduleTest {

    // 60초 대기 → 1000에서 600까지 100초 축소 → 30초 대기 → 200까지 50초 축소
    private final BorderSchedule schedule = new BorderSchedule(1000, List.of(
            new BorderPhase(60, 600, 100),
            new BorderPhase(30, 200, 50)));

    @Test
    void 처음에는_첫_단계_대기() {
        BorderSchedule.Step step = schedule.stepAt(0);
        assertEquals(0, step.phaseIndex());
        assertEquals(BorderSchedule.Kind.WAITING, step.kind());
        assertEquals(60, step.secondsLeft());
        assertEquals(1000, step.currentSize());
    }

    @Test
    void 대기가_끝나면_축소() {
        BorderSchedule.Step step = schedule.stepAt(60);
        assertEquals(BorderSchedule.Kind.SHRINKING, step.kind());
        assertEquals(1000, step.fromSize());
        assertEquals(600, step.toSize());
        assertEquals(100, step.secondsLeft());
    }

    @Test
    void 축소_중간_크기는_선형() {
        BorderSchedule.Step step = schedule.stepAt(110); // 축소 50초째
        assertEquals(800, step.currentSize(), 0.001);
    }

    @Test
    void 두번째_단계는_이전_목표에서_시작() {
        BorderSchedule.Step wait = schedule.stepAt(160);
        assertEquals(1, wait.phaseIndex());
        assertEquals(BorderSchedule.Kind.WAITING, wait.kind());
        assertEquals(600, wait.fromSize());

        BorderSchedule.Step shrink = schedule.stepAt(190);
        assertEquals(BorderSchedule.Kind.SHRINKING, shrink.kind());
        assertEquals(600, shrink.fromSize());
        assertEquals(200, shrink.toSize());
    }

    @Test
    void 모든_단계가_끝나면_최종_크기_유지() {
        assertEquals(240, schedule.totalSeconds());
        BorderSchedule.Step step = schedule.stepAt(240);
        assertEquals(BorderSchedule.Kind.FINISHED, step.kind());
        assertEquals(200, step.currentSize());
        assertEquals(200, schedule.finalSize());
        assertEquals(BorderSchedule.Kind.FINISHED, schedule.stepAt(99999).kind());
    }

    @Test
    void 단계가_없으면_바로_종료() {
        BorderSchedule empty = new BorderSchedule(500, List.of());
        assertEquals(BorderSchedule.Kind.FINISHED, empty.stepAt(0).kind());
        assertEquals(500, empty.finalSize());
    }

    @Test
    void 대기_0초_단계는_곧바로_축소() {
        BorderSchedule s = new BorderSchedule(100, List.of(new BorderPhase(0, 50, 10)));
        assertEquals(BorderSchedule.Kind.SHRINKING, s.stepAt(0).kind());
    }
}
