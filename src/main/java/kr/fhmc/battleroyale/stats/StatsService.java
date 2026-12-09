package kr.fhmc.battleroyale.stats;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * 전적 DB를 전용 작업 스레드 하나에서 다룹니다(서버가 멈추지 않도록).
 * 결과 콜백은 항상 메인 스레드에서 실행됩니다.
 */
public final class StatsService {

    /** DB 작업 */
    @FunctionalInterface
    public interface Query<T> {
        T run(StatsDatabase db) throws Exception;
    }

    private final Plugin plugin;
    private final File file;
    private final ExecutorService executor;
    private volatile StatsDatabase db;

    public StatsService(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.db");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, plugin.getName() + "-Stats");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void open() {
        executor.execute(() -> {
            try {
                db = StatsDatabase.open(file);
                plugin.getLogger().info("전적 DB를 열었습니다: " + file.getName());
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "전적 DB를 열지 못했습니다. 전적이 저장되지 않습니다.", e);
            }
        });
    }

    public boolean isAvailable() {
        return db != null;
    }

    /**
     * DB 작업을 비동기로 실행하고 결과를 메인 스레드에서 받습니다.
     * 실패하면 콘솔에 남기고 onError(메인 스레드)를 부릅니다.
     */
    public <T> void query(Query<T> query, Consumer<T> onResult, Consumer<Exception> onError) {
        CompletableFuture.runAsync(() -> {
            StatsDatabase current = db;
            try {
                if (current == null) {
                    throw new IllegalStateException("전적 DB를 사용할 수 없습니다.");
                }
                T result = query.run(current);
                runSync(() -> onResult.accept(result));
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "전적 DB 작업 실패", e);
                if (onError != null) {
                    runSync(() -> onError.accept(e));
                }
            }
        }, executor);
    }

    /** 한 판 기록을 저장합니다. 저장 후 afterSave(메인 스레드)를 부릅니다. */
    public void record(GameRecord game, Runnable afterSave) {
        query(db -> db.recordGame(game), id -> {
            plugin.getLogger().info("전적 저장: " + id + "번 판 (" + game.players().size() + "명)");
            if (afterSave != null) {
                afterSave.run();
            }
        }, null);
    }

    private void runSync(Runnable task) {
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    /** 남은 작업(저장 중인 판 등)을 끝내고 닫습니다. */
    public void close() {
        executor.execute(() -> {
            if (db != null) {
                try {
                    db.close();
                } catch (Exception e) {
                    plugin.getLogger().warning("전적 DB 닫기 실패: " + e.getMessage());
                }
                db = null;
            }
        });
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("전적 DB 작업이 10초 안에 끝나지 않았습니다.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
