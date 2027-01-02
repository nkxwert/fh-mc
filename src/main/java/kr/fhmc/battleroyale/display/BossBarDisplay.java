package kr.fhmc.battleroyale.display;

import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.phase.GamePhase;
import kr.fhmc.battleroyale.game.phase.KillPhase;
import kr.fhmc.battleroyale.util.TimeFormat;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import static kr.fhmc.battleroyale.util.Messages.mm;

/** 화면 위쪽 보스바: 현재 단계와 남은 시간, 자기장 상황을 보여줍니다. */
public final class BossBarDisplay {

    private final GameManager game;
    private String lastText;
    private final BossBar bar = BossBar.bossBar(mm("배틀로얄"), 1f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);

    public BossBarDisplay(GameManager game) {
        this.game = game;
    }

    public void show(Player player) {
        player.showBossBar(bar);
    }

    public void hideAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.hideBossBar(bar);
        }
    }

    public void update() {
        GameState state = game.state();
        GamePhase phase = game.phase();
        String text;
        float progress;
        BossBar.Color color;
        switch (state) {
            case LOBBY -> {
                int online = Bukkit.getOnlinePlayers().size();
                int min = game.settings().minPlayers();
                text = game.isLoading() ? "<yellow>맵을 준비하는 중입니다..."
                        : "<white>대기 중 <gray>· 접속 <white>" + online + "<gray>/" + min + "명";
                progress = Math.min(1f, (float) online / Math.max(1, min));
                color = game.isLoading() ? BossBar.Color.YELLOW : BossBar.Color.WHITE;
            }
            case PREP -> {
                text = "<green>광물 시간 <gray>· <white>" + TimeFormat.clock(phase.remaining()) + " <gray>남음 · PvP 금지";
                progress = ratio(phase.remaining(), phase.totalSeconds());
                color = BossBar.Color.GREEN;
            }
            case KILL -> {
                if (game.round().mode().survival()) {
                    text = "<gold>최후 생존전 · 무제한 <gray>· 자기장 <white>"
                            + (int)Math.ceil(((KillPhase) phase).border().size()) + " → 1×1";
                    progress = 1;
                    color = BossBar.Color.RED;
                    break;
                }
                if(game.round().mode().soup()) {
                    text="<gold>Soup PvP <gray>· <white>"+(phase.totalSeconds()==0?"무제한":TimeFormat.clock(phase.remaining()));
                    progress=ratio(phase.remaining(),phase.totalSeconds());
                    color=BossBar.Color.YELLOW;
                    break;
                }
                KillPhase kill = (KillPhase) phase;
                BorderSchedule.Step step = kill.border().current();
                if (step != null && step.kind() != BorderSchedule.Kind.FINISHED && kill.border().isSkipped(step)) {
                    text = "<red>킬타임 <gray>· 자기장 <white>" + (int) kill.border().size()
                            + " <gray>· 종료까지 <white>" + TimeFormat.clock(phase.remaining());
                    progress = ratio(phase.remaining(), phase.totalSeconds());
                } else if (step == null || step.kind() == BorderSchedule.Kind.FINISHED) {
                    text = "<red>킬타임 <gray>· 최종 자기장 <white>" + (int) kill.border().size()
                            + " <gray>· 종료까지 <white>" + TimeFormat.clock(phase.remaining());
                    progress = ratio(phase.remaining(), phase.totalSeconds());
                } else if (step.kind() == BorderSchedule.Kind.WAITING) {
                    int next = (int) kill.schedulePhase(step.phaseIndex()).targetSize();
                    text = "<red>킬타임 <gray>· 자기장 축소까지 <white>" + TimeFormat.clock(step.secondsLeft())
                            + " <gray>(" + (int) step.fromSize() + " → " + next + ")";
                    progress = ratio(step.secondsLeft(), step.duration());
                } else {
                    text = "<red><bold>자기장 축소 중</bold> <gray>· <white>" + (int) kill.border().size()
                            + " <gray>→ <white>" + (int) step.toSize() + " <gray>· " + TimeFormat.clock(step.secondsLeft());
                    progress = ratio(step.secondsLeft(), step.duration());
                }
                color = BossBar.Color.RED;
            }
            case END -> {
                if (phase.totalSeconds() <= 0) {
                    text = "<light_purple>게임 종료 <gray>· 관리자가 끝내면 로비로 이동";
                    progress = 1f;
                } else {
                    text = "<light_purple>게임 종료 <gray>· 로비 이동까지 <white>" + phase.remaining() + "초";
                    progress = ratio(phase.remaining(), phase.totalSeconds());
                }
                color = BossBar.Color.PURPLE;
            }
            default -> throw new IllegalStateException();
        }
        if (game.isPaused()) {
            text = "<yellow><bold>일시정지</bold> <gray>· " + text;
            color = BossBar.Color.YELLOW;
        }
        if (!text.equals(lastText)) {
            bar.name(mm(text));
            lastText = text;
        }
        bar.progress(Math.max(0f, Math.min(1f, progress)));
        bar.color(color);
    }

    private static float ratio(int remaining, int total) {
        return total <= 0 ? 1f : (float) remaining / total;
    }
}
