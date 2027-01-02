package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TeamColor;
import kr.fhmc.battleroyale.config.TeamMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 팀 관리: 로비의 수동 배정, 판 시작 시 배정, 스코어보드 팀(이름 색·머리 위 이름표·아군 공격) 반영.
 * 팀 조회는 비동기 채팅 이벤트에서도 쓰므로 동시성 안전한 맵을 씁니다.
 */
public final class TeamManager {

    private static final String TEAM_PREFIX = "br_team_";

    private final GameSettings settings;
    private final Scoreboard scoreboard;
    /** 로비에서 관리자가 정해 둔 배정(플레이어 → 팀 번호) */
    private final Map<UUID, Integer> manual = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> soupManual = new ConcurrentHashMap<>();
    private Map<UUID, Integer> assignments() { return settings.mode().soup() ? soupManual : manual; }
    /** 진행 중인 판의 배정 */
    private final Map<UUID, Integer> active = new ConcurrentHashMap<>();
    private volatile boolean teamGame;
    private int count;
    private List<TeamColor> colors = List.of();
    private boolean friendlyFire;

    public TeamManager(GameSettings settings, Scoreboard scoreboard) {
        this.settings = settings;
        this.scoreboard = scoreboard;
    }

    // ───────────────────────── 로비 수동 배정 ─────────────────────────

    /** 수동 배정된 팀 번호(없으면 null) */
    public Integer manualTeam(UUID id) {
        return assignments().get(id);
    }

    /** 수동 배정. team이 null이면 배정 해제 */
    public void setManualTeam(UUID id, Integer team) {
        if (team == null) {
            assignments().remove(id);
        } else {
            assignments().put(id, team);
        }
        applyScoreboard();
    }

    public void clearManual() {
        assignments().clear();
        applyScoreboard();
    }

    /** 팀 수가 줄어 범위를 벗어난 수동 배정을 지웁니다. */
    public void pruneManual() {
        assignments().values().removeIf(team -> team >= settings.teamCount());
    }

    // ───────────────────────── 판 진행 ─────────────────────────

    /**
     * 판 시작 전 배정 계산(아직 적용하지 않음).
     *
     * @throws IllegalArgumentException 정원 초과
     */
    public List<List<UUID>> plan(List<UUID> players) {
        Map<UUID, Integer> pre = settings.teamAssignment() == kr.fhmc.battleroyale.config.TeamAssignment.MANUAL
                ? new HashMap<>(assignments()) : Map.of();
        return TeamAssigner.assign(players, pre, settings.teamCount(), settings.teamSize(), new Random());
    }

    /** 판 시작: 배정을 확정하고 스코어보드에 반영합니다. layout이 null이면 개인전 */
    public void beginRound(List<List<UUID>> layout, boolean friendlyFire) {
        active.clear();
        teamGame = layout != null;
        this.friendlyFire = friendlyFire;
        if (teamGame) {
            count = layout.size();
            colors = settings.teamColors();
            for (int i = 0; i < layout.size(); i++) {
                for (UUID id : layout.get(i)) {
                    active.put(id, i);
                }
            }
        }
        applyScoreboard();
    }

    /** 판 종료: 로비 표시로 돌아갑니다. */
    public void endRound() {
        teamGame = false;
        active.clear();
        applyScoreboard();
    }

    public boolean isTeamGame() {
        return teamGame;
    }

    /** 진행 중인 판의 팀 번호(없으면 -1) */
    public int teamOf(UUID id) {
        return active.getOrDefault(id, -1);
    }

    public boolean sameTeam(UUID a, UUID b) {
        int ta = teamOf(a);
        return ta >= 0 && ta == teamOf(b);
    }

    public TeamColor color(int team) {
        List<TeamColor> list = teamGame ? colors : settings.teamColors();
        return list.get(Math.max(0, Math.min(list.size() - 1, team)));
    }

    /** "3팀" 같은 색 있는 이름 */
    public Component label(int team) {
        return Component.text((team + 1) + "팀", color(team).textColor());
    }

    /** 팀 색을 입힌 플레이어 이름 */
    public Component coloredName(UUID id, String name) {
        int team = teamOf(id);
        return Component.text(name, team >= 0 ? color(team).textColor() : NamedTextColor.WHITE);
    }

    // ───────────────────────── 스코어보드 ─────────────────────────

    /**
     * 스코어보드 팀을 다시 만듭니다.
     * - 진행 중인 팀전: 실제 배정, 다른 팀 이름표 숨김, 아군 공격 설정 반영
     * - 로비(팀전 설정 + 수동 배정): 배정 미리보기
     */
    public void applyScoreboard() {
        for (Team team : scoreboard.getTeams()) {
            if (team.getName().startsWith(TEAM_PREFIX)) {
                team.unregister();
            }
        }
        boolean lobbyPreview = !teamGame && settings.teamMode() == TeamMode.TEAM;
        if (!teamGame && !lobbyPreview) {
            return;
        }
        Map<UUID, Integer> source = teamGame ? active : assignments();
        int teams = teamGame ? count : settings.teamCount();
        Team[] created = new Team[teams];
        for (int i = 0; i < teams; i++) {
            TeamColor color = color(i);
            Team team = scoreboard.registerNewTeam(TEAM_PREFIX + i);
            team.color(color.textColor());
            team.prefix(Component.text("[" + (i + 1) + "팀] ", color.textColor()));
            team.setCanSeeFriendlyInvisibles(true);
            team.setAllowFriendlyFire(!teamGame || friendlyFire);
            team.setOption(Team.Option.NAME_TAG_VISIBILITY,
                    teamGame ? Team.OptionStatus.FOR_OWN_TEAM : Team.OptionStatus.ALWAYS);
            created[i] = team;
        }
        source.forEach((id, index) -> {
            if (index >= 0 && index < teams) {
                OfflinePlayer player = Bukkit.getOfflinePlayer(id);
                if (player.getName() != null) {
                    created[index].addEntry(player.getName());
                }
            }
        });
    }
}
