package kr.fhmc.battleroyale.display;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.stats.RankedEntry;
import kr.fhmc.battleroyale.stats.StatCategory;
import kr.fhmc.battleroyale.stats.StatsService;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Worlds;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 로비 TOP 10 순위판(TextDisplay 엔티티).
 * 엔티티는 월드에 저장하지 않고(persistent=false) 위치만 config.yml에 저장해 두었다가,
 * 서버 시작·청크 로드 때마다 다시 띄웁니다. 그래서 서버가 비정상 종료돼도 잔여 엔티티가 남지 않습니다.
 */
public final class LeaderboardDisplay implements Listener {

    public static final int SIZE = 10;

    private final Plugin plugin;
    private final GameSettings settings;
    private final StatsService stats;
    private final Map<StatCategory, TextDisplay> entities = new EnumMap<>(StatCategory.class);
    private final Map<StatCategory, List<RankedEntry>> cache = new EnumMap<>(StatCategory.class);
    private BukkitTask checkTask;
    private BukkitTask refreshTask;

    public LeaderboardDisplay(Plugin plugin, GameSettings settings, StatsService stats) {
        this.plugin = plugin;
        this.settings = settings;
        this.stats = stats;
    }

    public void start() {
        // 엔티티가 사라졌는지(청크 언로드 등) 자주 확인하고, 순위 데이터는 설정한 간격으로 다시 읽습니다.
        checkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::ensureAll, 40L, 100L);
        long interval = settings.leaderboardRefreshSeconds() * 20L;
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> refresh(), 60L, interval);
    }

    public void stop() {
        if (checkTask != null) {
            checkTask.cancel();
        }
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        for (StatCategory category : StatCategory.values()) {
            despawn(category);
        }
    }

    /** 이 위치에 순위판을 둡니다. */
    public void place(StatCategory category, Location location) {
        Location loc = location.clone();
        loc.setYaw(0);
        loc.setPitch(0);
        settings.setLeaderboardLocation(category.id(), loc);
        despawn(category);
        ensure(category);
        refresh(category);
    }

    /** 순위판을 없앱니다. 있었으면 true */
    public boolean remove(StatCategory category) {
        boolean had = settings.leaderboardLocation(category.id()) != null;
        settings.setLeaderboardLocation(category.id(), null);
        despawn(category);
        return had;
    }

    /** 모든 순위판의 데이터를 다시 읽습니다(판 종료 후 등). */
    public void refresh() {
        for (StatCategory category : StatCategory.values()) {
            if (settings.leaderboardLocation(category.id()) != null) {
                refresh(category);
            }
        }
    }

    private void refresh(StatCategory category) {
        int minGames = settings.kdMinGames();
        stats.query(db -> db.top(category, SIZE, minGames), list -> {
            cache.put(category, list);
            TextDisplay entity = entities.get(category);
            if (entity != null && entity.isValid()) {
                entity.text(render(category));
            }
        }, null);
    }

    private void ensureAll() {
        for (StatCategory category : StatCategory.values()) {
            ensure(category);
        }
    }

    /** 위치가 있고 청크가 로드돼 있는데 엔티티가 없으면 띄웁니다. */
    private void ensure(StatCategory category) {
        Location loc = settings.leaderboardLocation(category.id());
        TextDisplay entity = entities.get(category);
        if (loc == null || loc.getWorld() == null) {
            despawn(category);
            return;
        }
        if (entity != null && entity.isValid() && Worlds.same(entity.getWorld(), loc.getWorld())) {
            return;
        }
        if (!loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            return;
        }
        entities.put(category, loc.getWorld().spawn(loc, TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setBillboard(Display.Billboard.VERTICAL);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setBackgroundColor(Color.fromARGB(150, 0, 0, 0));
            td.setShadowed(true);
            td.setLineWidth(260);
            td.setViewRange(1.5f);
            td.addScoreboardTag("fhbr_leaderboard");
            td.text(render(category));
        }));
    }

    private void despawn(StatCategory category) {
        TextDisplay entity = entities.remove(category);
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (StatCategory category : StatCategory.values()) {
            Location loc = settings.leaderboardLocation(category.id());
            if (loc != null && Worlds.same(loc.getWorld(), event.getWorld())
                    && loc.getBlockX() >> 4 == event.getChunk().getX() && loc.getBlockZ() >> 4 == event.getChunk().getZ()) {
                Bukkit.getScheduler().runTask(plugin, () -> ensure(category));
            }
        }
    }

    private Component render(StatCategory category) {
        StringBuilder sb = new StringBuilder();
        sb.append("<gold><bold>🏆 ").append(category.displayName()).append(" TOP ").append(SIZE).append("</bold></gold>\n");
        List<RankedEntry> list = cache.get(category);
        if (list == null) {
            sb.append("<gray>불러오는 중...");
        } else if (list.isEmpty()) {
            sb.append("<gray>아직 기록이 없습니다");
        } else {
            for (RankedEntry entry : list) {
                String color = switch (entry.rank()) {
                    case 1 -> "<#ffd700>";
                    case 2 -> "<#c0c0c0>";
                    case 3 -> "<#cd7f32>";
                    default -> "<yellow>";
                };
                sb.append(color).append(entry.rank()).append(".</color> <white>")
                        .append(Messages.plainSafe(entry.stats().name())).append("</white> <gray>- ").append(value(category, entry))
                        .append('\n');
            }
            sb.setLength(sb.length() - 1);
        }
        if (category == StatCategory.KD) {
            sb.append("\n<dark_gray>").append(settings.kdMinGames()).append("판 이상 참가한 플레이어");
        }
        return Messages.mm(sb.toString());
    }

    private static String value(StatCategory category, RankedEntry entry) {
        var s = entry.stats();
        return switch (category) {
            case WINS -> "<gold>" + s.wins() + "승</gold> <dark_gray>(" + s.games() + "판)";
            case KILLS -> "<red>" + s.kills() + "킬</red> <dark_gray>(" + s.games() + "판)";
            case KD -> "<aqua>" + String.format(Locale.ROOT, "%.2f", s.kd()) + "</aqua> <dark_gray>(" + s.kills() + "/" + s.deaths() + ")";
        };
    }
}
