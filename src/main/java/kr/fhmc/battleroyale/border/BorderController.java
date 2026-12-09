package kr.fhmc.battleroyale.border;

import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 게임 월드의 월드보더(자기장)를 일정에 맞춰 움직입니다.
 * 킬타임 동안 매초 {@link #tick()}이 호출되며, 일시정지 중에는 호출되지 않습니다.
 */
public final class BorderController {

    private final World world;
    private final BorderSchedule schedule;
    private int elapsed;
    private String lastKey;
    private BorderSchedule.Step current;

    public BorderController(World world, BorderSchedule schedule) {
        this.world = world;
        this.schedule = schedule;
    }

    /** 킬타임 시작: 시작 크기로 맞추고 첫 구간을 적용합니다. */
    public void start() {
        elapsed = 0;
        lastKey = null;
        // 관리자가 미리 줄여 둔 경우 다시 커지지 않게 합니다.
        WorldBorder border = world.getWorldBorder();
        border.setSize(Math.min(schedule.startSize(), border.getSize()));
        apply(schedule.stepAt(0));
    }

    /** 1초 진행 */
    public void tick() {
        elapsed++;
        apply(schedule.stepAt(elapsed));
    }

    private void apply(BorderSchedule.Step step) {
        current = step;
        WorldBorder border = world.getWorldBorder();
        if (step.key().equals(lastKey)) {
            // 같은 구간 안: 축소 시작 10초 전 경고만 합니다.
            if (step.kind() == BorderSchedule.Kind.WAITING && step.secondsLeft() == 10 && !isSkipped(step)) {
                Messages.broadcast("<yellow>10초 후 자기장이 <white><size></white>까지 줄어듭니다!",
                        ph("size", (int) nextTarget(step)));
            }
            return;
        }
        lastKey = step.key();
        int number = step.phaseIndex() + 1;
        switch (step.kind()) {
            case WAITING -> {
                border.setSize(Math.min(step.fromSize(), border.getSize()));
                if (isSkipped(step)) {
                    return; // 목표가 지금 자기장보다 크면(작은 맵, 강제 축소 등) 이 단계는 조용히 건너뜁니다.
                }
                Messages.broadcast("<gold><n>단계 자기장</gold>이 <white><time></white> 후 <white><size></white>까지 줄어듭니다.",
                        ph("n", number), ph("time", TimeFormat.korean(step.secondsLeft())),
                        ph("size", (int) nextTarget(step)));
            }
            case SHRINKING -> {
                if (step.toSize() >= border.getSize()) {
                    return; // 관리자가 이미 더 작게 줄여 두었으면 이 축소는 건너뜁니다.
                }
                border.changeSize(step.toSize(), step.secondsLeft() * 20L);
                Messages.broadcast("<red><bold>자기장 축소!</bold></red> <white><size></white>까지 <white><time></white> 동안 줄어듭니다.",
                        ph("size", (int) step.toSize()), ph("time", TimeFormat.korean(step.secondsLeft())));
                world.getPlayers().forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f));
            }
            case FINISHED -> {
                border.setSize(Math.min(step.toSize(), border.getSize()));
                Messages.broadcast("<gray>자기장이 최종 크기 <white><size></white>에 도달했습니다.",
                        ph("size", (int) step.toSize()));
            }
        }
    }

    /**
     * 이 구간이 실제로는 자기장을 줄이지 않는지(목표가 현재 크기 이상).
     * 맵이 단계 목표보다 작거나 관리자가 미리 줄여 둔 경우입니다.
     */
    public boolean isSkipped(BorderSchedule.Step step) {
        double size = world.getWorldBorder().getSize();
        return switch (step.kind()) {
            case WAITING -> nextTarget(step) >= size;
            case SHRINKING -> step.toSize() >= size;
            case FINISHED -> false;
        };
    }

    private double nextTarget(BorderSchedule.Step waiting) {
        return schedule.phases().get(waiting.phaseIndex()).targetSize();
    }

    /** 일시정지: 현재 크기에서 축소를 멈춥니다. */
    public void pause() {
        WorldBorder border = world.getWorldBorder();
        border.setSize(border.getSize());
    }

    /** 재개: 축소 중이었다면 남은 시간 동안 목표 크기까지 다시 줄입니다. */
    public void resume() {
        if (current != null && current.kind() == BorderSchedule.Kind.SHRINKING
                && current.toSize() < world.getWorldBorder().getSize()) {
            world.getWorldBorder().changeSize(current.toSize(), current.secondsLeft() * 20L);
        }
    }

    /** 현재 구간 정보(표시용) */
    public BorderSchedule.Step current() {
        return current;
    }

    /** 현재 실제 자기장 크기 */
    public double size() {
        return world.getWorldBorder().getSize();
    }
}
