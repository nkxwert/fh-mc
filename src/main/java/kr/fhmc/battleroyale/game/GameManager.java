package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.display.BossBarDisplay;
import kr.fhmc.battleroyale.display.SidebarDisplay;
import kr.fhmc.battleroyale.game.phase.EndPhase;
import kr.fhmc.battleroyale.game.phase.GamePhase;
import kr.fhmc.battleroyale.game.phase.KillPhase;
import kr.fhmc.battleroyale.game.phase.LobbyPhase;
import kr.fhmc.battleroyale.game.phase.PrepPhase;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Permissions;
import kr.fhmc.battleroyale.util.PlayerReset;
import kr.fhmc.battleroyale.world.GameWorldManager;
import kr.fhmc.battleroyale.world.SpawnLocator;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 게임 흐름의 중심. 상태 전이, 1초 타이머, 참가자 관리, 승리 판정을 맡습니다.
 * 관리자 명령어(이후 GUI)와 이벤트 리스너는 모두 이 클래스를 통해 게임을 조작합니다.
 */
public final class GameManager {

    private final BattleRoyalePlugin plugin;
    private final GameSettings settings;
    private final GameWorldManager worlds;
    private final SpawnLocator spawnLocator;
    private final SidebarDisplay sidebar;
    private final BossBarDisplay bossBar;
    private final WinCondition winCondition = new SoloWinCondition();

    private final Map<UUID, Participant> participants = new LinkedHashMap<>();
    private final Map<UUID, Location> deathLocations = new HashMap<>();
    private int initialCount;
    /** 이번 판에 고정된 설정(게임 시작 시 복사) */
    private RoundConfig round;

    private GamePhase phase;
    private boolean paused;
    /** 맵 생성·스폰 탐색 중인지(아직 LOBBY 상태) */
    private boolean loading;
    /** 강제 종료 시 진행 중이던 로딩 작업을 무효화하기 위한 번호 */
    private int loadingToken;
    private BukkitTask ticker;

    public GameManager(BattleRoyalePlugin plugin, GameSettings settings, GameWorldManager worlds) {
        this.plugin = plugin;
        this.settings = settings;
        this.worlds = worlds;
        this.spawnLocator = new SpawnLocator(plugin.getLogger());
        this.sidebar = new SidebarDisplay(this);
        this.bossBar = new BossBarDisplay(this);
    }

    // ───────────────────────── 생명주기 ─────────────────────────

    public void enable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            attachDisplays(player);
        }
        transition(new LobbyPhase(this));
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void disable() {
        if (ticker != null) {
            ticker.cancel();
        }
        loadingToken++;
        if (state() != GameState.LOBBY || worlds.current() != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                sendToLobby(player);
            }
            worlds.deleteCurrent();
        }
        bossBar.hideAll();
        sidebar.detachAll();
    }

    private void tick() {
        if (phase != null && !paused) {
            phase.tick();
        }
        sidebar.update();
        bossBar.update();
    }

    /** 다음 단계로 넘어갑니다. */
    public void transition(GamePhase next) {
        if (phase != null) {
            phase.exit();
        }
        phase = next;
        paused = false;
        next.enter();
        sidebar.update();
        bossBar.update();
    }

    // ───────────────────────── 관리자 제어 ─────────────────────────

    /** 게임 시작: 맵 생성 → 스폰 탐색 → 광물 시간 */
    public void start(Audience by) {
        if (state() != GameState.LOBBY) {
            Messages.send(by, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        if (loading) {
            Messages.send(by, "<red>이미 맵을 준비하고 있습니다.");
            return;
        }
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (players.size() < settings.minPlayers()) {
            Messages.send(by, "<red>최소 <min>명이 있어야 시작할 수 있습니다. <gray>(현재 <now>명)",
                    ph("min", settings.minPlayers()), ph("now", players.size()));
            return;
        }
        loading = true;
        round = RoundConfig.of(settings);
        int token = ++loadingToken;
        Messages.broadcast("<yellow>게임 맵을 생성하는 중입니다... 잠시 서버가 멈출 수 있습니다.");

        // 공지가 먼저 전송되도록 한 틱 뒤에 월드를 만듭니다.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (token != loadingToken) {
                return;
            }
            World world;
            try {
                world = worlds.create(settings);
            } catch (RuntimeException e) {
                loading = false;
                plugin.getLogger().severe("게임 월드 생성 실패: " + e);
                Messages.broadcast("<red>게임 맵 생성에 실패했습니다. 콘솔을 확인해 주세요.");
                return;
            }
            Messages.broadcast("<yellow>안전한 시작 지점을 찾는 중입니다...");
            spawnLocator.find(world, players.size(), settings.mapSize(), settings.spawnMinDistance(), settings.spawnMaxAttempts())
                    .whenComplete((spawns, error) -> {
                        if (token != loadingToken) {
                            return; // 그 사이 강제 종료됨
                        }
                        loading = false;
                        if (error != null) {
                            plugin.getLogger().warning(error.getMessage());
                            Messages.broadcast("<red>시작 지점을 찾지 못해 게임을 취소했습니다. 다시 시작해 주세요.");
                            worlds.deleteCurrent();
                            return;
                        }
                        beginPrep(world, spawns, players);
                    });
        });
    }

    private void beginPrep(World world, List<Location> spawns, List<Player> players) {
        participants.clear();
        deathLocations.clear();
        for (Player player : players) {
            if (player.isOnline()) {
                participants.put(player.getUniqueId(), new Participant(player.getUniqueId(), player.getName()));
            }
        }
        initialCount = participants.size();
        if (initialCount == 0) {
            Messages.broadcast("<red>참가자가 모두 나가서 게임을 취소했습니다.");
            worlds.deleteCurrent();
            return;
        }
        transition(new PrepPhase(this, world, spawns));
    }

    public void pause(Audience by) {
        if (!state().isRunning()) {
            Messages.send(by, "<red>광물 시간이나 킬타임에만 일시정지할 수 있습니다.");
            return;
        }
        if (paused) {
            Messages.send(by, "<red>이미 일시정지 상태입니다.");
            return;
        }
        paused = true;
        phase.onPause();
        Messages.broadcast("<yellow><bold>게임이 일시정지되었습니다.</bold> <gray>타이머와 자기장이 멈춥니다.");
    }

    public void resume(Audience by) {
        if (!paused) {
            Messages.send(by, "<red>일시정지 상태가 아닙니다.");
            return;
        }
        paused = false;
        phase.onResume();
        Messages.broadcast("<green><bold>게임이 다시 시작되었습니다.</bold>");
    }

    /** 다음 단계로 건너뛰기 */
    public void skip(Audience by) {
        if (loading) {
            Messages.send(by, "<red>맵을 준비하는 중에는 건너뛸 수 없습니다.");
            return;
        }
        switch (state()) {
            case LOBBY -> start(by);
            case PREP -> {
                Messages.broadcast("<yellow>관리자가 광물 시간을 건너뛰었습니다.");
                transition(new KillPhase(this, worlds.current()));
            }
            case KILL -> finish(WinResult.draw("관리자가 킬타임을 건너뛰었습니다"));
            case END -> returnToLobby();
        }
    }

    /** 강제 종료: 승패 없이 바로 로비로 돌아갑니다. */
    public void forceStop(Audience by) {
        if (loading) {
            loadingToken++;
            loading = false;
            worlds.deleteCurrent();
            Messages.broadcast("<red>관리자가 게임 준비를 취소했습니다.");
            return;
        }
        if (state() == GameState.LOBBY) {
            Messages.send(by, "<red>진행 중인 게임이 없습니다.");
            return;
        }
        Messages.broadcast("<red><bold>관리자가 게임을 강제 종료했습니다.</bold>");
        returnToLobby();
    }

    /** 게임 종료 단계로 넘어갑니다. */
    public void finish(WinResult result) {
        if (!state().isRunning()) {
            return;
        }
        transition(new EndPhase(this, worlds.current(), result));
    }

    /** 모두 로비로 보내고 게임 월드를 지웁니다. */
    public void returnToLobby() {
        transition(new LobbyPhase(this));
        worlds.deleteCurrent();
        participants.clear();
        deathLocations.clear();
        initialCount = 0;
        round = null;
    }

    // ───────────────────────── 참가자 ─────────────────────────

    /** 참가자를 탈락시킵니다. killer가 참가자면 처치 수가 올라갑니다. */
    public void eliminate(Participant victim, Player killer, String reason) {
        if (!victim.alive()) {
            return;
        }
        victim.eliminate();
        Participant killerPart = killer != null ? participants.get(killer.getUniqueId()) : null;
        if (killerPart != null && killerPart != victim) {
            killerPart.addKill();
            Messages.broadcast("<red>☠</red> <white><victim></white>님이 <white><killer></white>님에게 처치되었습니다. <dark_gray>(생존 <alive>명)",
                    ph("victim", victim.name()), ph("killer", killer.getName()), ph("alive", aliveCount()));
        } else {
            Messages.broadcast("<red>☠</red> <white><victim></white>님이 탈락했습니다: <gray><reason></gray> <dark_gray>(생존 <alive>명)",
                    ph("victim", victim.name()), ph("reason", reason), ph("alive", aliveCount()));
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.2f);
        }
        Player victimPlayer = Bukkit.getPlayer(victim.id());
        if (victimPlayer != null) {
            Messages.title(victimPlayer, "<red><bold>탈락</bold>", "<gray>관전 모드로 전환됩니다");
        }
        checkWin();
    }

    private void checkWin() {
        if (!state().isRunning()) {
            return;
        }
        winCondition.check(participants.values(), initialCount).ifPresent(this::finish);
    }

    /** 킬타임 매초: 오프라인 참가자의 재접속 대기 시간을 셉니다. */
    public void tickOfflineParticipants() {
        for (Participant p : new ArrayList<>(participants.values())) {
            if (p.alive() && !p.online() && p.tickOffline() > round.reconnectSeconds()) {
                eliminate(p, null, "접속 종료");
                if (!state().isRunning()) {
                    return;
                }
            }
        }
    }

    // ───────────────────────── 이벤트 처리 ─────────────────────────

    public void handleJoin(Player player) {
        attachDisplays(player);
        if (state() == GameState.LOBBY) {
            sendToLobby(player);
            return;
        }
        Participant part = participants.get(player.getUniqueId());
        if (part != null && part.alive() && state().isRunning()) {
            if (worlds.isGameWorld(player.getWorld())) {
                part.markOnline();
                player.setGameMode(GameMode.SURVIVAL);
                Messages.broadcast("<white><name></white>님이 재접속했습니다.", ph("name", player.getName()));
                return;
            }
            eliminate(part, null, "게임 월드 이탈");
        }
        makeSpectator(player);
        Messages.send(player, "게임이 진행 중이라 <white>관전 모드</white>로 입장했습니다.");
    }

    public void handleQuit(Player player) {
        Participant part = participants.get(player.getUniqueId());
        if (part == null || !part.alive() || !state().isRunning()) {
            return;
        }
        part.markOffline();
        if (state() == GameState.KILL && round.reconnectSeconds() <= 0) {
            eliminate(part, null, "접속 종료");
            return;
        }
        Messages.broadcast("<white><name></white>님의 접속이 끊겼습니다. <dark_gray>(킬타임 중 <sec>초 안에 돌아오지 않으면 탈락)",
                ph("name", player.getName()), ph("sec", round.reconnectSeconds()));
    }

    public void handleDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Participant part = participants.get(player.getUniqueId());
        if (!state().isRunning() || part == null || !part.alive()) {
            return;
        }
        event.deathMessage(null);
        deathLocations.put(player.getUniqueId(), player.getLocation());
        eliminate(part, player.getKiller(), DeathCauses.korean(player));
        // 즉시 리스폰(게임룰도 켜져 있지만, 확실하게 처리)
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && player.isDead()) {
                player.spigot().respawn();
            }
        });
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (state() == GameState.LOBBY || worlds.current() == null) {
            event.setRespawnLocation(settings.lobbySpawn());
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    sendToLobby(player);
                }
            });
            return;
        }
        Location death = deathLocations.remove(player.getUniqueId());
        event.setRespawnLocation(death != null && worlds.isGameWorld(death.getWorld()) ? death : spectatorSpawn());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                makeSpectator(player);
            }
        });
    }

    // ───────────────────────── 플레이어 이동 ─────────────────────────

    /** 로비로 보내고 모험 모드로 초기화합니다. 관리자는 네더의 별을 받습니다. */
    public void sendToLobby(Player player) {
        PlayerReset.reset(player, GameMode.ADVENTURE);
        player.teleport(settings.lobbySpawn());
        if (Permissions.isAdmin(player)) {
            player.getInventory().setItem(4, Items.adminStar());
        }
    }

    /** 관전 모드로 전환하고, 게임 월드 밖에 있으면 게임 월드로 보냅니다. */
    public void makeSpectator(Player player) {
        World world = worlds.current();
        if (world == null) {
            sendToLobby(player);
            return;
        }
        PlayerReset.reset(player, GameMode.SPECTATOR);
        if (!world.equals(player.getWorld())) {
            player.teleport(spectatorSpawn());
        }
    }

    private Location spectatorSpawn() {
        World world = worlds.current();
        int y = world.getHighestBlockYAt(0, 0, HeightMap.MOTION_BLOCKING) + 15;
        return new Location(world, 0.5, y, 0.5);
    }

    private void attachDisplays(Player player) {
        sidebar.attach(player);
        bossBar.show(player);
    }

    // ───────────────────────── 조회 ─────────────────────────

    public GameState state() {
        return phase == null ? GameState.LOBBY : phase.state();
    }

    public GamePhase phase() {
        return phase;
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isLoading() {
        return loading;
    }

    public GameSettings settings() {
        return settings;
    }

    /** 이번 판 설정. 대기 중에는 현재 설정을 그대로 돌려줍니다. */
    public RoundConfig round() {
        return round != null ? round : RoundConfig.of(settings);
    }

    public GameWorldManager worlds() {
        return worlds;
    }

    public Collection<Participant> participants() {
        return participants.values();
    }

    public Participant participant(UUID id) {
        return participants.get(id);
    }

    public int aliveCount() {
        return (int) participants.values().stream().filter(Participant::alive).count();
    }
}
