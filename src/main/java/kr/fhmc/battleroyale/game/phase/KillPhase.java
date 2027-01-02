package kr.fhmc.battleroyale.game.phase;

import kr.fhmc.battleroyale.border.BorderController;
import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.config.BorderPhase;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.Participant;
import kr.fhmc.battleroyale.game.WinResult;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import kr.fhmc.battleroyale.util.Worlds;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;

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
    public BorderPhase schedulePhase(int index) {
        return game.round().borderPhases().get(index);
    }

    @Override
    public void enter() {
        setPvp(true);
        game.participants().forEach(p -> p.resetOfflineTimer());
        world.getPlayers().forEach(p -> {
            Messages.title(p, "<red><bold>킬타임 시작!</bold>", "<gray>이제 PvP가 허용됩니다");
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1f);
        });
        if (game.round().mode().survival()) {
            Messages.broadcast("<gold>최후 생존전 · 시간 무제한 · 최종 자기장 1×1 · "
                    + (game.isTeamGame() ? "마지막 팀 승리" : "마지막 1인 승리"));
        } else if (game.round().mode().soup()) {
            Messages.broadcast("<gold>Soup PvP 시작! 최다 킬 승리 · " +
                    (totalSeconds()==0 ? "무제한" : TimeFormat.korean(totalSeconds())));
        } else Messages.broadcast("<red><bold>킬타임 시작!</bold></red> 마지막 1인이 될 때까지 싸우세요. <dark_gray>(제한 시간 <time>)",
                ph("time", TimeFormat.korean(totalSeconds())));
        if (shrinking()) border.start();
        game.removePrepEffects();
        // 자기장 가까이 가면 화면 가장자리가 붉어집니다.
        world.getWorldBorder().setWarningDistance(game.round().borderWarningDistance());
        world.getWorldBorder().setWarningTimeTicks(game.round().borderWarningSeconds() * 20);
        game.modifiers().onKillStart(world);
    }

    @Override
    protected void onSecond(int remaining) {
        if (remaining < totalSeconds() || totalSeconds()==0) {
            if (shrinking()) border.tick();
            if (remaining>0 && isAnnounceSecond(remaining)) {
                Messages.broadcast("<red>킬타임 종료까지 <white><time></white> 남았습니다.", ph("time", TimeFormat.korean(remaining)));
            }
        }
        game.tickOfflineParticipants();
        warnOutsideBorder();
    }

    /** 자기장 밖에 있는 생존자: 경고 알림과 기본 피해 */
    private void warnOutsideBorder() {
        boolean alert = game.round().borderOutsideAlert();
        double baseDamage = game.round().borderBaseDamage();
        for (Participant part : game.participants()) {
            Player player = Bukkit.getPlayer(part.id());
            if (player == null || !part.alive() || !game.worlds().isGameWorld(player.getWorld())) {
                continue;
            }
            WorldBorder worldBorder = player.getWorld().getWorldBorder(); // 지옥이면 지옥 자기장
            if (worldBorder.isInside(player.getLocation())) {
                continue;
            }
            if (alert) {
                player.sendActionBar(Messages.mm("<red><bold>⚠ 자기장 밖!</bold></red> <yellow>안쪽으로 이동하세요"));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            }
            if (game.round().mode().survival() && world.getWorldBorder().getSize() <= 1.001) {
                player.damage(Math.max(1, baseDamage), DamageSource.builder(DamageType.OUTSIDE_BORDER).build());
            } else if (baseDamage > 0 && distanceOutside(worldBorder, player.getLocation()) > worldBorder.getDamageBuffer()) {
                // 자기장 피해로 처리 → 사망 원인 "자기장"
                player.damage(baseDamage, DamageSource.builder(DamageType.OUTSIDE_BORDER).build());
            }
        }
    }

    /** 자기장 경계 밖으로 나간 거리(안쪽이면 0) */
    static double distanceOutside(WorldBorder border, Location loc) {
        double half = border.getSize() / 2;
        double dx = Math.abs(loc.getX() - border.getCenter().getX()) - half;
        double dz = Math.abs(loc.getZ() - border.getCenter().getZ()) - half;
        return Math.max(0, Math.max(dx, dz));
    }

    @Override
    protected void onTimeUp() {
        if (game.round().mode().survival()) return;
        game.finish(game.round().mode().soup() ? game.ranking().result() : WinResult.draw("킬타임이 끝났습니다"));
    }

    @Override
    public void onPause() {
        setPvp(false);
        if (shrinking()) border.pause();
    }

    @Override
    public void onResume() {
        setPvp(true);
        if (shrinking()) border.resume();
    }

    private boolean shrinking() {
        return game.round().mode().on(kr.fhmc.battleroyale.config.ModeRules.Flag.BORDER);
    }

    private void setPvp(boolean enabled) {
        world.setGameRule(GameRules.PVP, enabled);
        // 다음 월드 동기화 틱 전에도 지옥에서 같은 규칙을 적용합니다.
        World nether = game.worlds().nether();
        if (nether != null) nether.setGameRule(GameRules.PVP, enabled);
    }
}
