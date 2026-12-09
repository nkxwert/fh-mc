package kr.fhmc.battleroyale.stats;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite 전적 저장소. 스레드 안전하지 않으므로 한 스레드(StatsService의 작업 스레드)에서만 씁니다.
 * <pre>
 * players      : 플레이어별 누적 전적
 * games        : 판 기록
 * game_players : 판별 참가자 기록
 * </pre>
 */
public final class StatsDatabase implements AutoCloseable {

    private static final int SCHEMA_VERSION = 1;

    private final Connection connection;

    private StatsDatabase(Connection connection) {
        this.connection = connection;
    }

    public static StatsDatabase open(File file) throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite 드라이버를 찾을 수 없습니다.", e);
        }
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        StatsDatabase db = new StatsDatabase(connection);
        db.migrate();
        return db;
    }

    private void migrate() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA foreign_keys=ON");
            int version;
            try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                version = rs.next() ? rs.getInt(1) : 0;
            }
            if (version < 1) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS players (
                            uuid TEXT PRIMARY KEY,
                            name TEXT NOT NULL,
                            wins INTEGER NOT NULL DEFAULT 0,
                            kills INTEGER NOT NULL DEFAULT 0,
                            deaths INTEGER NOT NULL DEFAULT 0,
                            games INTEGER NOT NULL DEFAULT 0,
                            best_kills INTEGER NOT NULL DEFAULT 0,
                            updated_at INTEGER NOT NULL DEFAULT 0
                        )""");
                st.execute("CREATE INDEX IF NOT EXISTS players_name ON players(name COLLATE NOCASE)");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS games (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            ended_at INTEGER NOT NULL,
                            team_count INTEGER NOT NULL,
                            duration INTEGER NOT NULL,
                            player_count INTEGER NOT NULL,
                            result TEXT NOT NULL,
                            draw INTEGER NOT NULL
                        )""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS game_players (
                            game_id INTEGER NOT NULL REFERENCES games(id) ON DELETE CASCADE,
                            uuid TEXT NOT NULL,
                            name TEXT NOT NULL,
                            team INTEGER NOT NULL,
                            kills INTEGER NOT NULL,
                            deaths INTEGER NOT NULL,
                            placement INTEGER NOT NULL,
                            survived INTEGER NOT NULL,
                            won INTEGER NOT NULL,
                            mvp INTEGER NOT NULL,
                            PRIMARY KEY (game_id, uuid)
                        )""");
                st.execute("CREATE INDEX IF NOT EXISTS game_players_uuid ON game_players(uuid, game_id DESC)");
                st.execute("PRAGMA user_version = " + SCHEMA_VERSION);
            }
        }
    }

    // ───────────────────────── 기록 ─────────────────────────

    /** 한 판을 저장하고 누적 전적에 더합니다. 저장된 판 번호를 돌려줍니다. */
    public long recordGame(GameRecord game) throws SQLException {
        boolean auto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            long id;
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO games (ended_at, team_count, duration, player_count, result, draw) VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, game.endedAt());
                ps.setInt(2, game.teamCount());
                ps.setInt(3, game.durationSeconds());
                ps.setInt(4, game.players().size());
                ps.setString(5, game.result());
                ps.setInt(6, game.draw() ? 1 : 0);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getLong(1);
                }
            }
            try (PreparedStatement gp = connection.prepareStatement(
                    "INSERT INTO game_players (game_id, uuid, name, team, kills, deaths, placement, survived, won, mvp) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                 PreparedStatement up = connection.prepareStatement("""
                         INSERT INTO players (uuid, name, wins, kills, deaths, games, best_kills, updated_at)
                         VALUES (?, ?, ?, ?, ?, 1, ?, ?)
                         ON CONFLICT(uuid) DO UPDATE SET
                             name = excluded.name,
                             wins = wins + excluded.wins,
                             kills = kills + excluded.kills,
                             deaths = deaths + excluded.deaths,
                             games = games + 1,
                             best_kills = MAX(best_kills, excluded.best_kills),
                             updated_at = excluded.updated_at""")) {
                for (GamePlayerRecord p : game.players()) {
                    gp.setLong(1, id);
                    gp.setString(2, p.id().toString());
                    gp.setString(3, p.name());
                    gp.setInt(4, p.team());
                    gp.setInt(5, p.kills());
                    gp.setInt(6, p.deaths());
                    gp.setInt(7, p.placement());
                    gp.setInt(8, p.survivedSeconds());
                    gp.setInt(9, p.won() ? 1 : 0);
                    gp.setInt(10, p.mvp() ? 1 : 0);
                    gp.addBatch();

                    up.setString(1, p.id().toString());
                    up.setString(2, p.name());
                    up.setInt(3, p.won() ? 1 : 0);
                    up.setInt(4, p.kills());
                    up.setInt(5, p.deaths());
                    up.setInt(6, p.kills());
                    up.setLong(7, game.endedAt());
                    up.addBatch();
                }
                gp.executeBatch();
                up.executeBatch();
            }
            connection.commit();
            return id;
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(auto);
        }
    }

    // ───────────────────────── 조회 ─────────────────────────

    public Optional<PlayerStats> player(UUID id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM players WHERE uuid = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(readPlayer(rs)) : Optional.empty();
            }
        }
    }

    /** 이름으로 찾습니다(대소문자 무시, 같은 이름이 여럿이면 최근 기록) */
    public Optional<PlayerStats> playerByName(String name) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM players WHERE name = ? COLLATE NOCASE ORDER BY updated_at DESC LIMIT 1")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(readPlayer(rs)) : Optional.empty();
            }
        }
    }

    /** 순위표 상위 limit명 */
    public List<RankedEntry> top(StatCategory category, int limit, int kdMinGames) throws SQLException {
        String sql = "SELECT * FROM players WHERE " + category.filter + " ORDER BY " + category.order + " LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int i = 1;
            if (category.needsMinGames()) {
                ps.setInt(i++, kdMinGames);
            }
            ps.setInt(i, limit);
            List<RankedEntry> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new RankedEntry(list.size() + 1, readPlayer(rs)));
                }
            }
            return list;
        }
    }

    /** 순위(순위표 조건에 안 맞으면 0) */
    public int rank(UUID id, StatCategory category, int kdMinGames) throws SQLException {
        String sql = "SELECT rn FROM (SELECT uuid, ROW_NUMBER() OVER (ORDER BY " + category.order + ") AS rn FROM players WHERE "
                + category.filter + ") WHERE uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int i = 1;
            if (category.needsMinGames()) {
                ps.setInt(i++, kdMinGames);
            }
            ps.setString(i, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** 내가 참가한 판 수 */
    public int gameCount(UUID id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM game_players WHERE uuid = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** 내가 참가한 판 목록(최근 순) */
    public List<PlayerGame> recentGames(UUID id, int offset, int limit) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT g.id, g.ended_at, g.team_count, g.duration, g.player_count, g.result, g.draw, gp.*
                FROM game_players gp JOIN games g ON g.id = gp.game_id
                WHERE gp.uuid = ? ORDER BY g.id DESC LIMIT ? OFFSET ?""")) {
            ps.setString(1, id.toString());
            ps.setInt(2, limit);
            ps.setInt(3, offset);
            List<PlayerGame> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new PlayerGame(rs.getLong(1), rs.getLong(2), rs.getInt(3), rs.getInt(4), rs.getInt(5),
                            rs.getString(6), rs.getInt(7) != 0, readGamePlayer(rs)));
                }
            }
            return list;
        }
    }

    /** 판 하나의 전체 기록 */
    public Optional<GameRecord> game(long id) throws SQLException {
        long endedAt;
        int teamCount;
        int duration;
        String result;
        boolean draw;
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM games WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                endedAt = rs.getLong("ended_at");
                teamCount = rs.getInt("team_count");
                duration = rs.getInt("duration");
                result = rs.getString("result");
                draw = rs.getInt("draw") != 0;
            }
        }
        List<GamePlayerRecord> players = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM game_players WHERE game_id = ? ORDER BY placement ASC, kills DESC, survived DESC, name COLLATE NOCASE")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    players.add(readGamePlayer(rs));
                }
            }
        }
        return Optional.of(new GameRecord(id, endedAt, teamCount, duration, result, draw, players));
    }

    private static PlayerStats readPlayer(ResultSet rs) throws SQLException {
        return new PlayerStats(UUID.fromString(rs.getString("uuid")), rs.getString("name"), rs.getInt("wins"),
                rs.getInt("kills"), rs.getInt("deaths"), rs.getInt("games"), rs.getInt("best_kills"));
    }

    private static GamePlayerRecord readGamePlayer(ResultSet rs) throws SQLException {
        return new GamePlayerRecord(UUID.fromString(rs.getString("uuid")), rs.getString("name"), rs.getInt("team"),
                rs.getInt("kills"), rs.getInt("deaths"), rs.getInt("placement"), rs.getInt("survived"),
                rs.getInt("won") != 0, rs.getInt("mvp") != 0);
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
