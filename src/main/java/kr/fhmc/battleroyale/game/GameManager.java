package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.util.Worlds;
import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.craft.Crafting;
import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.config.TeamMode;
import kr.fhmc.battleroyale.display.BossBarDisplay;
import kr.fhmc.battleroyale.display.SidebarDisplay;
import kr.fhmc.battleroyale.game.phase.EndPhase;
import kr.fhmc.battleroyale.game.phase.GamePhase;
import kr.fhmc.battleroyale.game.phase.KillPhase;
import kr.fhmc.battleroyale.game.phase.LobbyPhase;
import kr.fhmc.battleroyale.game.phase.PrepPhase;
import kr.fhmc.battleroyale.live.SupplyDrop;
import kr.fhmc.battleroyale.modifier.ModifierManager;
import kr.fhmc.battleroyale.util.Items;
import kr.fhmc.battleroyale.stats.GamePlayerRecord;
import kr.fhmc.battleroyale.stats.GameRecord;
import kr.fhmc.battleroyale.stats.MatchSummary;
import kr.fhmc.battleroyale.stats.StatsService;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import kr.fhmc.battleroyale.util.Permissions;
import kr.fhmc.battleroyale.util.PlayerReset;
import kr.fhmc.battleroyale.world.GameWorldManager;
import kr.fhmc.battleroyale.world.SpawnLocator;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import kr.fhmc.battleroyale.config.ModeRules.Flag;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 게임 흐름의 중심. 상태 전이, 1초 타이머, 참가자·팀 관리, 승리 판정, 실시간 개입을 맡습니다.
 * 관리자 명령어·GUI와 이벤트 리스너는 모두 이 클래스를 통해 게임을 조작합니다.
 */
public final class GameManager {
    private final Crafting crafting;

    public Crafting crafting() { return crafting; }

    private final BattleRoyalePlugin plugin;
    private final GameSettings settings;
    private final GameWorldManager worlds;
    private final SpawnLocator spawnLocator;
    private final SidebarDisplay sidebar;
    private final BossBarDisplay bossBar;
    private final TeamManager teams;
    private final ModifierManager modifiers;
    private final SupplyDrop supply;
    private final StatsService stats;
    /** 전적 저장이 끝난 뒤 실행(순위판 갱신 등) */
    private Runnable onRecorded = () -> { };

    /** 이번 판 시작 시각(광물 시간 시작, epoch 밀리초) */
    private long roundStartedAt;
    /** 팀전: 전멸한 팀의 순위(팀 번호 → 순위) */
    private final Map<Integer, Integer> teamPlacement = new HashMap<>();
    /** 시작 카운트다운 중 움직일 수 없는 참가자(→ 풀리는 시각) */
    private final Map<UUID, Long> frozenUntil = new ConcurrentHashMap<>();
    private final MultiKillTracker multiKills = new MultiKillTracker();

    /** 비동기 채팅 이벤트에서도 읽으므로 동시성 안전한 맵 */
    private final Map<UUID, Participant> participants = new ConcurrentHashMap<>();
    private final Map<UUID, Location> deathLocations = new HashMap<>();
    /** 게임 월드 이탈 감시: 마지막으로 게임 월드에 있던 위치, 밖에 있었던 시간(초) */
    private final Map<UUID, Location> lastGameLocations = new HashMap<>();
    private final Map<UUID, Integer> outsideSeconds = new HashMap<>();
    /** 시작 인원(개인전) 또는 시작 팀 수(팀전) */
    private int initialCount;
    /** 이번 판에 고정된 설정(게임 시작 시 복사) */
    private volatile RoundConfig round;
    private RoundConfig pendingDecision;
    private kr.fhmc.battleroyale.config.KitSettings roundKit;
    private WinCondition winCondition = new SoloWinCondition();

    private volatile GamePhase phase;
    private boolean paused;
    /** 맵 생성·스폰 탐색 중인지(아직 LOBBY 상태) */
    private boolean loading;
    /** 강제 종료 시 진행 중이던 로딩 작업을 무효화하기 위한 번호 */
    private int loadingToken;
    private BukkitTask ticker;
    private BukkitTask respawnTicker;
    private static final class Countdown {
        int ticks;
        boolean direct;
        Countdown(int seconds) { ticks = seconds * 20; }
    }

    private final DeathRetention retention = new DeathRetention();
    private final Map<UUID,Countdown> respawns = new HashMap<>();
    // Teleports can fire listeners which change the queue. Reuse a snapshot.
    private final List<UUID> respawnIds = new ArrayList<>();
    private final Map<UUID,Location> starts = new HashMap<>();
    private final FarmChests farms = new FarmChests();

    private final KillRanking.Cache standings = new KillRanking.Cache();

    public KillRanking ranking() { return standings.get(participants.values(), isTeamGame()); }

    private void tickRespawns() {
        respawnIds.clear();
        for (UUID id : respawns.keySet()) respawnIds.add(id);
        for (UUID id : respawnIds) {
            Countdown timer = respawns.get(id);
            if (timer == null) continue;
            Participant part=participants.get(id);
            if (part==null || part.alive()) { respawns.remove(id); continue; }
            if (!part.online()) continue;
            Player player=Bukkit.getPlayer(id);
            if (player==null || player.isDead() || player.getGameMode()!=GameMode.SPECTATOR) continue;
            int left=timer.ticks;
            if (left>1) {
                timer.ticks--;
                if (left%20==0) player.sendActionBar(Messages.mm("<green>부활까지 "+left/20+"초"));
                continue;
            }
            if (player.teleport(respawnPoint(id))) completeRespawn(player, part, timer);
        }
    }

    private Location respawnPoint(UUID id) {
        Location target = starts.get(id);
        World world = worlds.current();
        if (target != null && world.getWorldBorder().isInside(target) && target.getBlock().isPassable()
                && target.clone().add(0, 1, 0).getBlock().isPassable()
                && target.clone().subtract(0, 1, 0).getBlock().getType().isSolid()) {
            return target.clone();
        }
        return world.getHighestBlockAt(0, 0, HeightMap.MOTION_BLOCKING_NO_LEAVES)
                .getLocation().add(.5, 1, .5);
    }

    /** Paper가 새 플레이어 상태를 적용한 직후 한 번만 지급한다. */
    public void afterRespawn(Player player) {
        UUID id = player.getUniqueId();
        Countdown timer = respawns.get(id);
        if (timer == null || !timer.direct) return;
        timer.direct = false;
        completeRespawn(player, participants.get(id), timer);
    }

    private void completeRespawn(Player player, Participant part, Countdown timer) {
        if (!state().isRunning() || paused || part == null || part.alive() || !player.isOnline()
                || participants.get(part.id()) != part || !respawns.remove(part.id(), timer)) return;
        part.revive();
        part.markOnline();
        boolean kept = retention.consume(part.id());
        prepare(player, kept);
        equip(player, kept);
        player.setNoDamageTicks(20);
    }

    public GameManager(BattleRoyalePlugin plugin, GameSettings settings, GameWorldManager worlds, StatsService stats) {
        this.plugin = plugin;
        crafting = new Crafting(this);
        this.stats = stats;
        this.settings = settings;
        this.worlds = worlds;
        this.spawnLocator = new SpawnLocator(plugin.getLogger());
        this.sidebar = new SidebarDisplay(this);
        this.bossBar = new BossBarDisplay(this);
        this.teams = new TeamManager(settings, sidebar.scoreboard());
        this.modifiers = new ModifierManager(plugin, this);
        this.supply = new SupplyDrop(plugin, this);
        // 로비에서 팀 설정이 바뀌면 이름 색 미리보기를 갱신
        settings.addChangeListener(() -> {
            if (state() == GameState.LOBBY && !teams.isTeamGame()) {
                teams.pruneManual();
                teams.applyScoreboard();
            }
        });
    }

    // ───────────────────────── 생명주기 ─────────────────────────

    public void enable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            attachDisplays(player);
        }
        teams.applyScoreboard();
        transition(new LobbyPhase(this));
        respawnTicker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!respawns.isEmpty() && state().isRunning() && !paused) tickRespawns();
        }, 1L, 1L);
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void disable() {
        if (respawnTicker != null) respawnTicker.cancel();
        farms.clear();
        if (ticker != null) {
            ticker.cancel();
        }
        loadingToken++;
        modifiers.deactivate();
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
            if (state().isRunning()) {
                farms.tick();
                modifiers.onSecond();
            }
        }
        if (state().isRunning()) {
            checkOutsideGameWorld();
            worlds.syncNether();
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

    /** 게임 시작: (팀 배정) → 맵 생성 → 스폰 탐색 → 광물 시간 */
    public void start(Audience by) {
        if (state() != GameState.LOBBY) {
            Messages.send(by, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        if (loading) {
            Messages.send(by, "<red>이미 맵을 준비하고 있습니다.");
            return;
        }
        List<UUID> players = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        if (players.size() < settings.minPlayers()) {
            Messages.send(by, "<red>최소 <min>명이 있어야 시작할 수 있습니다. <gray>(현재 <now>명)",
                    ph("min", settings.minPlayers()), ph("now", players.size()));
            return;
        }
        RoundConfig config = RoundConfig.of(settings);
        List<List<UUID>> layout = null;
        if (config.isTeamGame()) {
            try {
                layout = teams.plan(players);
            } catch (IllegalArgumentException e) {
                Messages.send(by, "<red>" + e.getMessage() + " <gray>팀 수나 팀 인원을 늘려 주세요.");
                return;
            }
        }
        if (config.mode().survival() && (layout == null ? players.size() : layout.stream().filter(t -> !t.isEmpty()).count()) < 2) {
            Messages.send(by, "<red>최후 생존전에는 최소 두 명 또는 두 팀이 필요합니다.");
            return;
        }
        crafting.selectRecipes(config.mode().soup());
        round = config;
        roundKit = settings.kit(config.mode().soup()).snapshot();
        loading = true;
        int token = ++loadingToken;
        int spawnCount = layout == null ? players.size() : (int) layout.stream().filter(t -> !t.isEmpty()).count();
        List<List<UUID>> finalLayout = layout;
        Messages.broadcast("<yellow>게임 맵을 생성하는 중입니다... 잠시 서버가 멈출 수 있습니다.");

        // 공지가 먼저 전송되도록 한 틱 뒤에 월드를 만듭니다.
        StartRoster roster = new StartRoster(players, settings.minPlayers());
        Bukkit.getScheduler().runTask(plugin, () -> createAndPlace(token, 1, spawnCount, roster, finalLayout));
    }

    /** 무작위 시드에서 시작 지점을 못 찾으면(대부분 바다 등) 새 맵으로 다시 시도하는 횟수 */
    private static final int MAX_MAP_ATTEMPTS = 3;

    record StartRoster(List<UUID> ids, int minimum) {
        List<UUID> eligible(java.util.function.Predicate<UUID> online) {
            List<UUID> present = ids.stream().filter(online).toList();
            return present.size() >= minimum ? present : List.of();
        }
    }

    private void createAndPlace(int token, int attempt, int spawnCount, StartRoster roster, List<List<UUID>> layout) {
        if (token != loadingToken) {
            return;
        }
        World world;
        try {
            world = worlds.create(settings, round.mode());
        } catch (RuntimeException e) {
            loading = false;
            round = null;
            plugin.getLogger().severe("게임 월드 생성 실패: " + e);
            Messages.broadcast("<red>게임 맵 생성에 실패했습니다. 콘솔을 확인해 주세요.");
            return;
        }
        Messages.broadcast("<yellow>안전한 시작 지점을 찾는 중입니다...");
        int distance = settings.spawnMinDistance();
        if (round.mode().arena()) distance = Math.min(16, distance);
        spawnLocator.find(world, spawnCount, round.mode().mapSize(settings.mapSize()), distance, settings.spawnMaxAttempts())
                .whenComplete((spawns, error) -> {
                    if (token != loadingToken) {
                        return; // 그 사이 강제 종료됨
                    }
                    List<UUID> present = roster.eligible(id -> {
                        Player player = Bukkit.getPlayer(id);
                        return player != null && player.isOnline();
                    });
                    if (present.isEmpty()) {
                        loading = false;
                        round = null;
                        worlds.deleteCurrent();
                        Messages.broadcast("<red>맵 준비 중 참가 인원이 부족해 게임을 취소했습니다. <gray>(최소 <min>명)",
                                ph("min", roster.minimum()));
                        return;
                    }
                    if (error != null) {
                        plugin.getLogger().warning(error.getMessage());
                        worlds.deleteCurrent();
                        if (settings.isRandomSeed() && attempt < MAX_MAP_ATTEMPTS) {
                            Messages.broadcast("<yellow>시작 지점이 부족한 맵이라 새 맵을 만듭니다... <gray>(<n>/<max>)",
                                    ph("n", attempt + 1), ph("max", MAX_MAP_ATTEMPTS));
                            Bukkit.getScheduler().runTask(plugin,
                                    () -> createAndPlace(token, attempt + 1, spawnCount, roster, layout));
                            return;
                        }
                        loading = false;
                        round = null;
                        Messages.broadcast(settings.isRandomSeed()
                                ? "<red>시작 지점을 찾지 못해 게임을 취소했습니다. 맵 크기를 늘리거나 다시 시작해 주세요."
                                : "<red>이 시드에서 시작 지점을 찾지 못해 게임을 취소했습니다. 다른 시드나 더 큰 맵을 써 주세요.");
                        return;
                    }
                    loading = false;
                    beginPrep(world, spawns, present, layout);
                });
    }

    private void beginPrep(World world, List<Location> spawns, List<UUID> players, List<List<UUID>> layout) {
        starts.clear();
        retention.clear();
        respawns.clear();
        farms.clear();
        standings.clear();
        participants.clear();
        crafting.reset();
        deathLocations.clear();
        lastGameLocations.clear();
        outsideSeconds.clear();
        teamPlacement.clear();
        frozenUntil.clear();
        multiKills.clear();
        roundStartedAt = System.currentTimeMillis();
        Map<UUID, Location> spawnOf = new HashMap<>();
        List<Location> shuffled = new ArrayList<>(spawns);
        java.util.Collections.shuffle(shuffled);

        if (layout == null) {
            int index = 0;
            for (UUID id : players) {
                Player player = Bukkit.getPlayer(id);
                if (player != null && player.isOnline()) {
                    participants.put(player.getUniqueId(), new Participant(player.getUniqueId(), player.getName()));
                    spawnOf.put(player.getUniqueId(), shuffled.get(index++ % shuffled.size()));
                }
            }
            initialCount = participants.size();
            winCondition = new SoloWinCondition();
        } else {
            int spawnIndex = 0;
            Set<Integer> startedTeams = new HashSet<>();
            for (int team = 0; team < layout.size(); team++) {
                if (layout.get(team).isEmpty()) {
                    continue;
                }
                Location teamSpawn = shuffled.get(spawnIndex++ % shuffled.size());
                for (UUID id : layout.get(team)) {
                    Player player = Bukkit.getPlayer(id);
                    if (player != null && player.isOnline()) {
                        participants.put(id, new Participant(id, player.getName(), team));
                        spawnOf.put(id, teamSpawn);
                        startedTeams.add(team);
                    }
                }
            }
            initialCount = startedTeams.size();
            winCondition = new TeamWinCondition();
        }
        if (participants.isEmpty() || (round.mode().survival() && initialCount < 2)) {
            participants.clear();
            Messages.broadcast("<red>남은 인원 또는 팀이 부족해 게임을 취소했습니다.");
            round = null;
            worlds.deleteCurrent();
            return;
        }
        starts.putAll(spawnOf);
        farms.start(world,round.mode(),settings.supply(round.mode().soup()),spawns);
        teams.beginRound(layout, round.friendlyFire());
        modifiers.activate(round.modifiers(), world);
        transition(new PrepPhase(this, world, spawnOf));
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
        Messages.broadcast("<yellow><bold>게임이 일시정지되었습니다.</bold> <gray>타이머와 자기장이 멈추고 PvP가 차단됩니다.");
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
            case KILL -> {
                if (round.mode().survival()) Messages.send(by, "<red>최후 생존전은 건너뛸 수 없습니다. 취소하려면 강제 종료를 사용하세요.");
                else finish(round.mode().killRace() ? ranking().result() : WinResult.draw("관리자가 킬타임을 건너뛰었습니다"));
            }
            case END -> returnToLobby();
        }
    }

    /** 강제 종료: 승패 없이 바로 로비로 돌아갑니다. */
    public void forceStop(Audience by) {
        if (loading) {
            loadingToken++;
            loading = false;
            round = null;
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
        paused=false;
        if (round.mode().killRace()) for (String line:ranking().top(10)) Messages.broadcast("<gold>"+line);
        farms.clear();
        GameRecord record = buildRecord(result);
        transition(new EndPhase(this, worlds.current(), result));
        // 승리 연출이 먼저 보이도록 2초 뒤 요약
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (state() == GameState.END) {
                announceSummary(record);
            }
        }, 40L);
        stats.record(record, onRecorded);
    }

    /** 이번 판 기록을 만듭니다(순위·생존 시간·MVP 포함). */
    private GameRecord buildRecord(WinResult result) {
        long now = System.currentTimeMillis();
        boolean teamGame = round().isTeamGame();
        KillRanking kills=round.mode().killRace()?ranking():null;
        List<GamePlayerRecord> list = new ArrayList<>();
        for (Participant p : participants.values()) {
            boolean won = result.winners().contains(p.id());
            int placement;
            if (kills!=null) placement=kills.place(p);
            else if (won) {
                placement = 1;
            } else if (teamGame) {
                // 무승부로 끝났을 때 살아남은 팀은 공동 1위
                placement = aliveInTeam(p.team()) > 0 ? 1 : teamPlacement.getOrDefault(p.team(), initialCount);
            } else {
                placement = p.alive() ? 1 : p.placement();
            }
            if (round.mode().survival() && !won) placement = Math.max(2, placement);
            long end = p.alive() ? now : p.eliminatedAt();
            int survived = (int) Math.max(0, (end - roundStartedAt) / 1000);
            list.add(new GamePlayerRecord(p.id(), p.name(), p.team(), p.kills(), p.deaths(), placement, survived, won, false));
        }
        list = MatchSummary.markMvp(list);
        String text;
        if (result.isDraw()) {
            text = "무승부: " + result.reason();
        } else if (result.team() >= 0) {
            text = (result.team() + 1) + "팀 승리";
        } else {
            Participant winner = participants.get(result.winners().getFirst());
            text = (winner != null ? winner.name() : "?") + " 승리";
        }
        int duration = (int) Math.max(0, (now - roundStartedAt) / 1000);
        return new GameRecord(0, now, teamGame ? initialCount : 0, duration, round.mode().soup()?"Soup PvP · "+text:text, result.isDraw(), list);
    }

    /** 판 종료 요약: MVP, 처치 순위, 개인 기록 */
    private void announceSummary(GameRecord record) {
        Messages.broadcast("<gold>━━━━━━ <bold>이번 판 요약</bold> ━━━━━━");
        record.players().stream().filter(GamePlayerRecord::mvp).findFirst().ifPresent(mvp ->
                Messages.broadcast("<yellow>⭐ MVP</yellow> <name> <gray>· 처치 <white><kills></white> · 생존 <white><time>",
                        ph("name", teams.coloredName(mvp.id(), mvp.name())), ph("kills", mvp.kills()),
                        ph("time", TimeFormat.clock(mvp.survivedSeconds()))));
        List<GamePlayerRecord> ranking = MatchSummary.killRanking(record.players(), 5);
        if (!ranking.isEmpty()) {
            Messages.broadcast("<gray>처치 순위");
            for (int i = 0; i < ranking.size(); i++) {
                GamePlayerRecord r = ranking.get(i);
                Messages.broadcast(" <yellow><n>.</yellow> <name> <gray>- <white><kills>킬",
                        ph("n", i + 1), ph("name", teams.coloredName(r.id(), r.name())), ph("kills", r.kills()));
            }
        }
        int outOf = record.teamGame() ? record.teamCount() : record.players().size();
        for (GamePlayerRecord r : record.players()) {
            Player player = Bukkit.getPlayer(r.id());
            if (player != null) {
                Messages.send(player, "<gray>내 기록: <white><place>위</white>/<out><unit> · 처치 <white><kills></white> · 생존 <white><time></white>"
                                + (r.mvp() ? " <yellow>⭐MVP" : ""),
                        ph("place", r.placement()), ph("out", outOf), ph("unit", record.teamGame() ? "팀" : "명"),
                        ph("kills", r.kills()), ph("time", TimeFormat.clock(r.survivedSeconds())));
            }
        }
        Messages.broadcast("<dark_gray>/전적 으로 지난 판 기록을 볼 수 있습니다.");
    }

    /** 모두 로비로 보내고 게임 월드를 지웁니다. */
    public void returnToLobby() {
        modifiers.deactivate();
        teams.endRound();
        transition(new LobbyPhase(this));
        worlds.deleteCurrent();
        starts.clear();
        retention.clear();
        respawns.clear();
        farms.clear();
        standings.clear();
        participants.clear();
        crafting.reset();
        deathLocations.clear();
        lastGameLocations.clear();
        outsideSeconds.clear();
        frozenUntil.clear();
        initialCount = 0;
        round = null;
        crafting.selectRecipes(settings.mode().soup());
    }

    // ───────────────────────── 실시간 개입 ─────────────────────────

    /** 자기장을 지금 바로 target 크기까지 seconds초 동안 줄입니다(0초면 즉시). */
    public boolean forceShrink(Audience by, double target, int seconds) {
        World world = worlds.current();
        if (!state().isRunning() || world == null) {
            Messages.send(by, "<red>게임 중에만 쓸 수 있습니다.");
            return false;
        }
        WorldBorder border = world.getWorldBorder();
        if (target >= border.getSize()) {
            Messages.send(by, "<red>목표 크기가 현재 크기(<size>)보다 작아야 합니다.", ph("size", (int) border.getSize()));
            return false;
        }
        if (seconds <= 0) {
            border.setSize(target);
        } else {
            border.changeSize(target, seconds * 20L);
        }
        Messages.broadcast("<red><bold>자기장 긴급 축소!</bold></red> <white><size></white>까지 <white><time></white> 줄어듭니다.",
                ph("size", (int) target), ph("time", seconds <= 0 ? "즉시" : seconds + "초 동안"));
        for (Player player : world.getPlayers()) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f);
        }
        return true;
    }

    /** 탈락한 참가자를 자기장 안 무작위 안전 지점에 지급품과 함께 부활시킵니다. */
    public void revive(Audience by, UUID id) {
        Participant part = participants.get(id);
        Player player = Bukkit.getPlayer(id);
        World world = worlds.current();
        if (!state().isRunning() || world == null) {
            Messages.send(by, "<red>게임 중에만 부활시킬 수 있습니다.");
            return;
        }
        if (round.mode().survival()) {
            Messages.send(by, "<red>최후 생존전에서는 부활할 수 없습니다.");
            return;
        }
        if (part == null || part.alive()) {
            Messages.send(by, "<red>탈락한 참가자만 부활시킬 수 있습니다.");
            return;
        }
        if (player == null) {
            Messages.send(by, "<red>접속 중인 플레이어만 부활시킬 수 있습니다.");
            return;
        }
        int life = part.deaths();
        int size = (int) Math.max(1, world.getWorldBorder().getSize());
        spawnLocator.find(world, 1, size, 0, 40).whenComplete((spots, error) -> {
            if (!state().isRunning() || participants.get(id) != part || part.alive() || part.deaths() != life
                    || !player.isOnline() || player.isDead()) {
                return;
            }
            Location spot = error == null ? spots.getFirst()
                    : world.getHighestBlockAt(0, 0, HeightMap.MOTION_BLOCKING_NO_LEAVES).getLocation().add(0.5, 1, 0.5);
            // SpawnLocator가 청크를 로드한 뒤에만 부활을 확정한다.
            if (!world.getWorldBorder().isInside(spot) || !player.teleport(spot)
                    || !Worlds.same(player.getWorld(), world)) {
                Messages.send(by, "<red>부활 위치로 이동할 수 없습니다. 다시 시도하세요.");
                return;
            }
            if (!state().isRunning() || participants.get(id) != part || part.alive() || part.deaths() != life
                    || !player.isOnline() || player.isDead()) return;
            part.revive();
            part.markOnline();
            teamPlacement.remove(part.team());
            boolean kept = retention.consume(id);
            respawns.remove(id);
            prepare(player, kept);
            equip(player, kept);
            Messages.title(player, "<green><bold>부활!</bold>", "<gray>관리자가 부활시켰습니다");
            Messages.broadcast("<green>✚</green> <name>님이 부활했습니다. <dark_gray>(생존 <alive>명)",
                    ph("name", coloredName(part)), ph("alive", aliveCount()));
        });
    }

    /** 관리자 탈락 처리: 아이템을 그 자리에 떨어뜨리고 관전으로 바꿉니다. */
    public void adminEliminate(Audience by, UUID id) {
        Participant part = participants.get(id);
        if (!state().isRunning() || part == null || !part.alive()) {
            Messages.send(by, "<red>생존 중인 참가자만 탈락시킬 수 있습니다.");
            return;
        }
        Player player = Bukkit.getPlayer(id);
        if (player != null && worlds.isGameWorld(player.getWorld())) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && !item.isEmpty()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), item);
                }
            }
            player.getInventory().clear();
        }
        eliminate(part, null, "관리자 처리");
        if (player != null && state() != GameState.LOBBY) {
            makeSpectator(player);
        }
    }

    /** 전체 공지(채팅 + 화면 제목) */
    public void announce(String text) {
        Messages.broadcast("<gold><bold>[공지]</bold></gold> <white><text>", ph("text", text));
        for (Player player : Bukkit.getOnlinePlayers()) {
            Messages.title(player, "<gold><bold>공지</bold>", "<white><text>", ph("text", text));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1f);
        }
    }

    // ───────────────────────── 참가자 ─────────────────────────

    /** 시작/부활 전 상태 초기화(서바이벌, 공격 속도) */
    public void prepare(Player player) {
        prepare(player, false);
    }

    private void prepare(Player player, boolean kept) {
        PlayerReset.reset(player, GameMode.SURVIVAL, kept);
        AttributeInstance attackSpeed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (attackSpeed != null) {
            attackSpeed.setBaseValue(round().attackSpeed());
        }
    }

    /** 지급품과 특수 규칙 개인 효과 적용(텔레포트 후) */
    public void equip(Player player) {
        equip(player, false);
    }

    private void equip(Player player, boolean kept) {
        // "광물 시간 동안" 효과는 남은 광물 시간만큼만(킬타임 중 부활이면 주지 않음)
        int prepLeft = switch (state()) {
            case KILL, END -> 0;
            case PREP -> phase.remaining();
            default -> round().prepSeconds();
        };
        if (kept) {
            roundKit.applyEffects(player, prepLeft);
            modifiers.applyTo(player);
            return;
        }
        roundKit.apply(player, prepLeft, round.mode().on(Flag.NO_OFFHAND));
        modifiers.applyTo(player);
        if (round.mode().on(Flag.SWORD)) {
            var inv = player.getInventory();
            boolean hasSword = java.util.Arrays.stream(inv.getStorageContents())
                    .anyMatch(item -> item != null && item.getType().name().endsWith("_SWORD"));
            if (!hasSword && inv.firstEmpty() != -1) {
                inv.setItem(inv.firstEmpty(), ItemStack.of(Material.IRON_SWORD));
            }
        }
        crafting.give(player);
        giveSoups(player,round.mode().startSoups());
    }

    private void giveSoups(Player player,int count) {
        for(int i=0;i<count && player.getInventory().firstEmpty()!=-1;i++)
            player.getInventory().addItem(ItemStack.of(Material.MUSHROOM_STEW));
    }

    /** 광물 시간이 끝나면(건너뛰기 포함) "광물 시간 동안" 효과를 없앱니다. */
    public void removePrepEffects() {
        for (Participant part : participants.values()) {
            Player player = Bukkit.getPlayer(part.id());
            if (player != null && part.alive()) {
                roundKit.removePrepEffects(player);
            }
        }
    }

    /** 참가자를 탈락시킵니다. killer가 참가자면 처치 수가 올라갑니다. */
    public void eliminate(Participant victim, Player killer, String reason) {
        if (!victim.alive()) {
            return;
        }
        // 개인전 순위 = 탈락 직전 생존 인원(4명 중 첫 탈락이면 4위)
        victim.eliminate(aliveCount(), System.currentTimeMillis());
        if (round.mode().survival()) victim.outTick(Bukkit.getCurrentTick());
        if (round().isTeamGame() && victim.team() >= 0 && aliveInTeam(victim.team()) == 0) {
            teamPlacement.put(victim.team(), aliveTeamCount() + 1);
        }
        Participant killerPart = killer != null ? participants.get(killer.getUniqueId()) : null;
        Player victimOnline = Bukkit.getPlayer(victim.id());
        if (victimOnline != null && worlds.isGameWorld(victimOnline.getWorld())) {
            victimOnline.getWorld().strikeLightningEffect(victimOnline.getLocation()); // 피해 없는 번개 연출
        }
        if (killerPart != null && killerPart != victim && (!round.mode().soup()
                || (state()==GameState.KILL && !paused && (!isTeamGame() || killerPart.team()!=victim.team())))) {
            giveSoups(killer,round.mode().reward());
            standings.recordKill(killerPart);
            Messages.broadcast("<red>☠</red> <victim>님이 <killer>님에게 처치되었습니다. <dark_gray>(생존 <alive>명)",
                    ph("victim", coloredName(victim)), ph("killer", coloredName(killerPart)), ph("alive", aliveCount()));
            killer.sendActionBar(Messages.mm("<red><bold>⚔ 처치!</bold></red> <gray>(<white><kills>킬</white>)", ph("kills", killerPart.kills())));
            killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
            int streak = multiKills.register(killerPart.id(), System.currentTimeMillis());
            if (streak >= 2) {
                Messages.broadcast("<gold><bold><label>!</bold></gold> <killer>님이 연속으로 처치했습니다.",
                        ph("label", MultiKillTracker.label(streak)), ph("killer", coloredName(killerPart)));
                Messages.title(killer, "<gold><bold>" + MultiKillTracker.label(streak) + "!</bold>", "");
            }
        } else {
            Messages.broadcast("<red>☠</red> <victim>님이 탈락했습니다: <gray><reason></gray> <dark_gray>(생존 <alive>명)",
                    ph("victim", coloredName(victim)), ph("reason", reason), ph("alive", aliveCount()));
        }
        if (round().isTeamGame() && victim.team() >= 0 && aliveInTeam(victim.team()) == 0) {
            Messages.broadcast("<dark_red><bold>✖</bold></dark_red> <team>이 전멸했습니다. <dark_gray>(남은 팀 <teams>)",
                    ph("team", teams.label(victim.team())), ph("teams", aliveTeamCount()));
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.2f);
        }
        Player victimPlayer = Bukkit.getPlayer(victim.id());
        if (victimPlayer != null) {
            Messages.title(victimPlayer, "<red><bold>탈락</bold>", "<gray>관전 모드로 전환됩니다");
        }
        checkWin();
        if (state().isRunning() && !round.mode().soup()) {
            announceRemaining();
        }
    }

    /** 막판 알림: 남은 생존자 3명·2명, 최후의 결투 */
    private void announceRemaining() {
        if (round().isTeamGame()) {
            if (aliveTeamCount() == 2 && initialCount > 2) {
                List<Component> labels = new ArrayList<>();
                participants.values().stream().filter(Participant::alive).map(Participant::team).distinct().sorted()
                        .forEach(t -> labels.add(teams.label(t)));
                duel(labels.get(0), labels.get(1));
            }
            return;
        }
        int alive = aliveCount();
        if (alive == 2 && initialCount > 2) {
            List<Participant> last = participants.values().stream().filter(Participant::alive).toList();
            duel(coloredName(last.get(0)), coloredName(last.get(1)));
        } else if (alive == 3 && initialCount > 3) {
            Messages.broadcast("<yellow><bold>남은 생존자 3명!</bold>");
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendActionBar(Messages.mm("<yellow><bold>남은 생존자 3명!"));
            }
        }
    }

    private void duel(Component a, Component b) {
        Messages.broadcast("<dark_red><bold>⚔ 최후의 결투!</bold></dark_red> <a> <gray>vs</gray> <b>", ph("a", a), ph("b", b));
        for (Player player : Bukkit.getOnlinePlayers()) {
            Messages.title(player, "<dark_red><bold>최후의 결투</bold>", "<a> <gray>vs</gray> <b>", ph("a", a), ph("b", b));
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1f);
        }
    }

    // ───────────────────────── 게임 월드 이탈 ─────────────────────────

    /**
     * 살아 있는 참가자가 게임 월드 밖(관리자 /tp 등)에 있으면 설정한 시간 뒤 마지막 위치로 되돌립니다.
     * 일시정지 중에도 동작합니다. 밖에서 죽어도 탈락은 그대로 처리됩니다(handleDeath).
     */
    private void checkOutsideGameWorld() {
        World world = worlds.current();
        if (world == null || round == null) {
            return;
        }
        int limit = round.returnSeconds();
        for (Participant part : participants.values()) {
            Player player = Bukkit.getPlayer(part.id());
            if (player == null || !part.alive() || player.isDead()) {
                continue;
            }
            if (worlds.isGameWorld(player.getWorld())) {
                lastGameLocations.put(part.id(), player.getLocation());
                outsideSeconds.remove(part.id());
                continue;
            }
            // 첫 비동기 스폰 이동이 끝나기 전에는 로비에 있어도 이탈이 아닙니다.
            if (limit <= 0 || (state() == GameState.PREP && isFrozen(part.id())
                    && !lastGameLocations.containsKey(part.id()))) {
                continue;
            }
            int seconds = outsideSeconds.merge(part.id(), 1, Integer::sum);
            if (seconds == 1) {
                Messages.send(player, "<yellow>게임 월드 밖에 있습니다. <white><sec>초</white> 뒤 원래 자리로 돌아갑니다.",
                        ph("sec", limit));
            }
            if (seconds >= limit) {
                outsideSeconds.remove(part.id());
                Location back = lastGameLocations.get(part.id());
                player.teleport(back != null && worlds.isGameWorld(back.getWorld()) ? back : spectatorSpawn());
                Messages.send(player, "<green>게임 월드로 돌아왔습니다.");
                plugin.getLogger().info(player.getName() + "님이 게임 월드 밖에 있어 원래 자리로 되돌렸습니다.");
            }
        }
    }

    /** 게임 진행 중 살아 있는 참가자인지(로비 보호 제외 판단용) */
    public boolean isAliveParticipant(Player player) {
        Participant part = participants.get(player.getUniqueId());
        return state().isRunning() && part != null && part.alive();
    }

    // ───────────────────────── 시작 카운트다운 ─────────────────────────

    /** 참가자를 seconds초 동안 제자리에 묶습니다. */
    public void freeze(UUID id, int seconds) {
        frozenUntil.put(id, System.currentTimeMillis() + seconds * 1000L);
    }

    public void unfreeze(UUID id) {
        frozenUntil.remove(id);
    }

    public boolean isFrozen(UUID id) {
        Long until = frozenUntil.get(id);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() >= until) {
            frozenUntil.remove(id);
            return false;
        }
        return true;
    }

    public BattleRoyalePlugin plugin() {
        return plugin;
    }

    private void checkWin() {
        if (!state().isRunning()) {
            return;
        }
        if (round.mode().survival()) {
            if ((round.isTeamGame() ? aliveTeamCount() : aliveCount()) > 1) return;
            if (pendingDecision == round) return;
            RoundConfig match = pendingDecision = round;
            // 같은 틱의 폭발, 자기장 피해 등을 모두 처리한 다음 승자를 결정한다.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (pendingDecision == match) pendingDecision = null;
                if (match != round || !state().isRunning() || participants.isEmpty()) return;
                winCondition.check(participants.values(), initialCount).ifPresent(result ->
                        finish(result.isDraw() ? Finalists.decide(participants.values(), match.isTeamGame()) : result));
            });
            return;
        }
        if (round.mode().soup()) {
            if (respawns.isEmpty() && aliveCount() == 0) finish(ranking().result());
            return;
        }
        if (round.mode().on(Flag.RESPAWN)) return;
        winCondition.check(participants.values(), initialCount).ifPresent(this::finish);
    }

    /** 킬타임 매초: 오프라인 참가자의 재접속 대기 시간을 셉니다. */
    public void tickOfflineParticipants() {
        for (Participant p : new ArrayList<>(participants.values())) {
            if (!p.online() && (p.alive() || respawns.containsKey(p.id()))
                    && p.tickOffline() > round().reconnectSeconds()) {
                expireDisconnected(p);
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
        if (part != null && state().isRunning() && respawns.containsKey(part.id())) {
            part.markOnline();
            makeSpectator(player);
            Messages.send(player, "<green>재접속했습니다. 부활 대기를 이어갑니다.");
            return;
        }
        if (part != null && part.alive() && state().isRunning()) {
            if (worlds.isGameWorld(player.getWorld())) {
                part.markOnline();
                player.setGameMode(GameMode.SURVIVAL);
                Messages.broadcast("<name>님이 재접속했습니다.", ph("name", coloredName(part)));
                return;
            }
            eliminate(part, null, "게임 월드 이탈");
        }
        makeSpectator(player);
        Messages.send(player, "게임이 진행 중이라 <white>관전 모드</white>로 입장했습니다.");
    }

    private void expireDisconnected(Participant part) {
        if (part.alive()) {
            eliminate(part, null, "접속 종료");
        } else if (respawns.remove(part.id()) != null) {
            // 이미 사망 처리된 참가자이므로 사망 수와 인벤세이브는 그대로 둔다.
            deathLocations.remove(part.id());
            Messages.broadcast("<name>님의 재접속 시간이 지나 부활이 취소되었습니다.", ph("name", coloredName(part)));
            checkWin();
        }
    }

    public void handleQuit(Player player) {
        Participant part = participants.get(player.getUniqueId());
        if (part == null || !state().isRunning() || (!part.alive() && !respawns.containsKey(part.id()))) {
            return;
        }
        part.markOffline();
        if (state() == GameState.KILL && round().reconnectSeconds() <= 0) {
            expireDisconnected(part);
            return;
        }
        Messages.broadcast("<name>님의 접속이 끊겼습니다. <dark_gray>(킬타임 중 <sec>초 안에 돌아오지 않으면 탈락)",
                ph("name", coloredName(part)), ph("sec", round().reconnectSeconds()));
    }

    public void handleDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Participant part = participants.get(player.getUniqueId());
        if (!state().isRunning() || part == null || !part.alive()) {
            return;
        }
        if (state() == GameState.PREP) unfreeze(part.id());
        event.deathMessage(null);
        deathLocations.put(player.getUniqueId(), player.getLocation());
        retention.onDeath(event, round.mode());
        if (round.mode().on(Flag.RESPAWN)) {
            part.eliminate(0,System.currentTimeMillis());
            respawns.put(part.id(), new Countdown(round.mode().respawnDelay()));
            event.getDrops().clear();
            event.setDroppedExp(0);
            Player killer=player.getKiller();
            Participant attacker=killer==null ? null : participant(killer.getUniqueId());
            if (attacker!=null && attacker!=part && state()==GameState.KILL && !paused &&
                    (!isTeamGame() || attacker.team()!=part.team())) {
                standings.recordKill(attacker);
                giveSoups(killer,round.mode().reward());
                Messages.broadcast("<gold>"+attacker.name()+" ⚔ "+part.name()+" · "+attacker.kills()+"킬");
            }
        } else eliminate(part, player.getKiller(), DeathCauses.korean(player));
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
        Participant dead = participant(player.getUniqueId());
        Location death = deathLocations.remove(player.getUniqueId());
        Countdown timer = respawns.get(player.getUniqueId());
        boolean direct = timer != null && dead != null && !dead.alive() && state().isRunning()
                && !paused && round.mode().instantRespawn();
        if (direct) {
            timer.direct = true;
            event.setRespawnLocation(respawnPoint(dead.id()));
        } else {
            event.setRespawnLocation(death != null && worlds.isGameWorld(death.getWorld()) ? death : spectatorSpawn());
        }
        // 즉시 부활 성공 시 대기열에서 제거된다. 일시정지와 일반 부활만 관전으로 전환한다.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && state()!=GameState.LOBBY && participant(player.getUniqueId())==dead
                    && respawns.get(player.getUniqueId()) == timer && (dead==null || !dead.alive())) {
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
        PlayerReset.reset(player, GameMode.SPECTATOR, retention.pending(player.getUniqueId()));
        if (!Worlds.same(world, player.getWorld())) {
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
        GamePhase current = phase;
        return current == null ? GameState.LOBBY : current.state();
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
        RoundConfig current = round;
        return current != null ? current : RoundConfig.of(settings);
    }

    public GameWorldManager worlds() {
        return worlds;
    }

    public TeamManager teams() {
        return teams;
    }

    public ModifierManager modifiers() {
        return modifiers;
    }

    public StatsService stats() {
        return stats;
    }

    public void setOnRecorded(Runnable onRecorded) {
        this.onRecorded = onRecorded;
    }

    public SupplyDrop supply() {
        return supply;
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

    public int aliveInTeam(int team) {
        return (int) participants.values().stream().filter(p -> p.alive() && p.team() == team).count();
    }

    public int aliveTeamCount() {
        return (int) participants.values().stream().filter(Participant::alive).map(Participant::team).distinct().count();
    }

    /** 팀 색을 입힌 참가자 이름 */
    public Component coloredName(Participant participant) {
        return teams.coloredName(participant.id(), participant.name());
    }

    /** 현재 판이 팀전인지 */
    public boolean isTeamGame() {
        return state() != GameState.LOBBY && round().teamMode() == TeamMode.TEAM;
    }
}
