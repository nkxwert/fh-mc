package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.border.BorderController;
import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.WinResult;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.GameRules;
import org.bukkit.Sound;
import org.bukkit.World;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 킬타임: PvP가 허용되고 자기장이 단계별로 줄어듭니다. */
public final class KillPhase extends GamePhase {

    private final World world;
    private final BorderController border;

    public KillPhase(GameManager game, World world) {
        super(game, game.round().killSeconds());
        this.world = world;
        this.border = new BorderController(world,
                new BorderSchedule(game.round().borderStartSize(), game.round().borderPhases()));
    }

    @Override
    public GameState state() {
        return GameState.KILL;
    }

    public BorderController border() {
        return border;
    }

    /** 이번 판 자기장 단계 설정(index번째) */
    public kr.fhmc.battleroyale.config.BorderPhase schedulePhase(int index) {
        return game.round().borderPhases().get(index);
    }

    @Override
    public void enter() {
        world.setGameRule(GameRules.PVP, true);
        game.participants().forEach(p -> p.resetOfflineTimer());
        world.getPlayers().forEach(p -> {
            Messages.title(p, "<red><bold>킬타임 시작!</bold>", "<gray>이제 PvP가 허용됩니다");
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1f);
        });
        Messages.broadcast("<red><bold>킬타임 시작!</bold></red> 마지막 1인이 될 때까지 싸우세요. <dark_gray>(제한 시간 <time>)",
                ph("time", TimeFormat.korean(totalSeconds())));
        border.start();
        game.modifiers().onKillStart(world);
    }

    @Override
    protected void onSecond(int remaining) {
        if (remaining < totalSeconds()) {
            border.tick();
            if (isAnnounceSecond(remaining)) {
                Messages.broadcast("<red>킬타임 종료까지 <white><time></white> 남았습니다.", ph("time", TimeFormat.korean(remaining)));
            }
        }
        game.tickOfflineParticipants();
    }

    @Override
    protected void onTimeUp() {
        game.finish(WinResult.draw("킬타임이 끝났습니다"));
    }

    @Override
    public void onPause() {
        border.pause();
    }

    @Override
    public void onResume() {
        border.resume();
    }
}
