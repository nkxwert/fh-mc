package kr.fhmc.battleroyale.display;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.phase.GamePhase;
import kr.fhmc.battleroyale.game.phase.KillPhase;
import kr.fhmc.battleroyale.util.TimeFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.List;

import static kr.fhmc.battleroyale.util.Messages.mm;

/**
 * 오른쪽 사이드바 스코어보드. 모든 플레이어가 같은 스코어보드를 공유합니다.
 * (팀 색·이름표도 이 스코어보드의 팀 기능을 씁니다. {@link kr.fhmc.battleroyale.game.TeamManager} 참고)
 */
public final class SidebarDisplay {

    private final GameManager game;
    private final Scoreboard scoreboard;
    private final Objective objective;
    private List<Component> previous = List.of();

    public SidebarDisplay(GameManager game) {
        this.game = game;
        this.scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        this.objective = scoreboard.registerNewObjective("br_sidebar", Criteria.DUMMY,
                mm("<gradient:#ff5555:#ffaa00><bold>배틀로얄</bold></gradient>"));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
    }

    public Scoreboard scoreboard() {
        return scoreboard;
    }

    public void attach(Player player) {
        player.setScoreboard(scoreboard);
    }

    public void detachAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getScoreboard() == scoreboard) {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
    }

    public void update() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.text(" "));
        GameState state = game.state();
        if (state == GameState.LOBBY) {
            lines.add(mm(game.isLoading() ? "<gray>상태: <yellow>맵 생성 중..." : "<gray>상태: <white>대기 중"));
            lines.add(mm("<gray>접속자: <white>" + Bukkit.getOnlinePlayers().size() + "명"));
            lines.add(mm("<gray>최소 인원: <white>" + game.settings().minPlayers() + "명"));
        } else {
            GamePhase phase = game.phase();
            lines.add(mm("<gray>단계: " + state.color() + state.displayName()));
            String time = phase.totalSeconds() <= 0 ? "무제한" : TimeFormat.clock(phase.remaining());
            lines.add(mm("<gray>남은 시간: <white>" + time + (game.isPaused() ? " <red>(정지)" : "")));
            lines.add(Component.text(" "));
            if (game.isTeamGame()) {
                lines.add(mm("<gray>생존 팀: <white>" + game.aliveTeamCount() + "팀"));
            }
            lines.add(mm("<gray>생존자: <white>" + game.aliveCount() + "명"));
            if (game.round().mode().survival()) {
                lines.add(mm("<gold>최후 생존전 · 최종 1×1"));
                lines.add(mm("<gray>자기장: <white>" + borderText()));
            } else if(game.round().mode().soup()) {
                lines.add(mm("<gold>Soup PvP"));
                for(String line:game.ranking().top(5)) lines.add(Component.text(line));
            } else lines.add(mm("<gray>자기장: <white>" + borderText()));
        }
        lines.add(Component.text(" "));
        setLines(lines);
    }

    private String borderText() {
        World world = game.worlds().current();
        if (world == null) {
            return "-";
        }
        int size = (int) Math.round(world.getWorldBorder().getSize());
        if (game.phase() instanceof KillPhase kill && kill.border().current() != null) {
            BorderSchedule.Step step = kill.border().current();
            if (step.kind() == BorderSchedule.Kind.SHRINKING && !kill.border().isSkipped(step)) {
                return size + " <red>→ " + (int) step.toSize();
            }
        }
        return String.valueOf(size);
    }

    private void setLines(List<Component> lines) {
        boolean resized = previous.size() != lines.size();
        for (int i = 0; i < lines.size(); i++) {
            boolean changed = i >= previous.size() || !lines.get(i).equals(previous.get(i));
            if (!resized && !changed) continue;
            Score score = objective.getScore("line" + i);
            if (resized) score.setScore(lines.size() - i);
            if (changed) score.customName(lines.get(i));
        }
        for (int i = lines.size(); i < previous.size(); i++) scoreboard.resetScores("line" + i);
        previous = lines;
    }
}
