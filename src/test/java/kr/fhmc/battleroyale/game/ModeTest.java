package kr.fhmc.battleroyale.game;

import kr.fhmc.battleroyale.config.ModeRules;
import static kr.fhmc.battleroyale.config.ModeRules.Flag.*;
import kr.fhmc.battleroyale.game.phase.GamePhase;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModeTest {
    @Test void oldConfigAndModeIsolation() {
        var c=new YamlConfiguration();
        var br=ModeRules.read(c);
        assertFalse(br.soup());
        assertTrue(br.on(CUSTOM) && br.on(PREP) && br.on(BORDER));
        assertFalse(br.on(RESPAWN) || br.on(MIX));
        c.set("game.soup",true);
        var soup=ModeRules.read(c);
        assertEquals(1200,soup.duration());
        assertTrue(soup.on(RAPID) && soup.on(RESPAWN) && soup.on(MIX));
        assertFalse(soup.on(CUSTOM) || soup.on(PREP) || soup.on(BORDER));
        c.set("rules.soup.seconds",0);
        c.set("rules.soup.mix",false);
        assertFalse(ModeRules.read(c).on(MIX));
        assertEquals(0,ModeRules.read(c).duration());
        assertTrue(soup.on(MIX));
        c.set("game.soup",false);
        assertEquals(br,ModeRules.read(c));
    }

    @Test void instantRespawnHonorsModeAndKeepsDelay() {
        var config = new YamlConfiguration();
        config.set("game.soup",true);
        config.set("rules.soup.delay",7);
        var instant = ModeRules.read(config);
        assertTrue(instant.instantRespawn());
        assertEquals(0,instant.respawnDelay());
        assertEquals(7,instant.delay());
        config.set("rules.soup.instant_respawn",false);
        assertEquals(7,ModeRules.read(config).respawnDelay());
        config.set("rules.soup.instant_respawn",true);
        config.set("rules.soup.respawn",false);
        assertFalse(ModeRules.read(config).instantRespawn());
        config.set("game.soup",false);
        config.set("rules.battle.respawn",true);
        config.set("rules.battle.instant_respawn",true);
        assertFalse(ModeRules.read(config).instantRespawn());
    }

    @Test void liveTimer() {
        GameManager match=mock(GameManager.class);
        var phase=new GamePhase(match,3) {
            int ended;
            public GameState state(){return GameState.KILL;}
            protected void onTimeUp(){ended++;}
        };
        when(match.phase()).thenReturn(phase);
        phase.tick();
        assertEquals(2,phase.remaining());
        phase.setRemaining(0);
        for(int i=0;i<1000;i++) phase.tick();
        assertEquals(0,phase.ended);
        phase.setRemaining(2);
        phase.tick();
        phase.tick();
        assertEquals(1,phase.ended);
        assertThrows(IllegalArgumentException.class,()->phase.setRemaining(-1));
    }

    @Test void individualAndTeamWins() {
        var a=new Participant(UUID.randomUUID(),"Alpha",0);
        var b=new Participant(UUID.randomUUID(),"Bravo",0);
        var c=new Participant(UUID.randomUUID(),"Charlie",1);
        var players=List.of(a,b,c);
        assertTrue(new KillRanking(players,false).result().isDraw());
        a.addKill(); b.addKill(); c.addKill(); c.addKill();
        assertEquals(List.of(c.id()),new KillRanking(players,false).result().winners());
        assertTrue(new KillRanking(players,true).result().isDraw());
        b.addKill(); b.eliminate(0,0);
        var ranking=new KillRanking(players,true);
        assertEquals(1,ranking.place(b));
        assertEquals(2,ranking.place(c));
        assertEquals(List.of(a.id(),b.id()),ranking.result().winners());
    }

    @Test void largeMatches() {
        for(int size:new int[]{20,50,100}) {
            List<Participant> players=new ArrayList<>();
            for(int i=0;i<size;i++) players.add(new Participant(UUID.randomUUID(),"P"+i));
            for(int tick=0;tick<1000;tick++) {
                players.get(tick%size).addKill();
                var ranking=new KillRanking(players,false);
                assertEquals(1,ranking.place(players.getFirst()));
                assertEquals(5,ranking.top(5).size());
                assertEquals(tick%size!=0,ranking.result().isDraw());
            }
        }
    }

    @Test void repeatedDisplaysAndNewRound() {
        var cache = new KillRanking.Cache();
        var a = new Participant(UUID.randomUUID(), "A", 0);
        var b = new Participant(UUID.randomUUID(), "B", 1);
        var players = List.of(a, b);
        var original = cache.get(players, false);
        assertSame(original.top(5), cache.get(players, false).top(5));
        cache.recordKill(b);
        var updated = cache.get(players, false);
        assertNotSame(original, updated);
        assertEquals(1, updated.place(b));
        assertEquals(2, updated.place(a));
        assertEquals(1, cache.get(players, true).result().team());
        cache.clear();
        assertTrue(cache.get(List.of(a), true).result().isDraw());
    }

    @Test void mixedUpdatesMatchFreshStandings() {
        Random rng = new Random(42);
        var players = new ArrayList<Participant>();
        for (int i = 0; i < 100; i++) players.add(new Participant(new UUID(0,i), "P"+i, i%8));
        var cache = new KillRanking.Cache();
        for (int i = 0; i < 1000; i++) {
            if (rng.nextInt(4)==0) cache.recordKill(players.get(rng.nextInt(players.size())));
            boolean teams = i/100%2==0;
            var expected = new KillRanking(players,teams);
            var actual = cache.get(players,teams);
            assertEquals(expected.top(5),actual.top(5));
            assertEquals(expected.top(10),actual.top(10));
            assertEquals(expected.result(),actual.result());
            for (var p : players) assertEquals(expected.place(p),actual.place(p));
        }
    }
}
