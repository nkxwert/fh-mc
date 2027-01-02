package kr.fhmc.battleroyale.game;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FinalistsTest {
    @Test void lastTickThenKillsDamageAndStableOrder() {
        var a = new Participant(new UUID(0,1),"a",0);
        var b = new Participant(new UUID(0,2),"b",1);
        var c = new Participant(new UUID(0,3),"c",0);
        a.outTick(9);
        b.outTick(9);
        c.outTick(8);
        c.addKill();
        c.addKill();
        var all = List.of(c,b,a);
        assertEquals(List.of(b.id()),Finalists.decide(all,false).winners());
        a.recordDamage(5);
        assertEquals(List.of(a.id()),Finalists.decide(all,false).winners());
        b.addKill();
        assertEquals(List.of(b.id()),Finalists.decide(all,false).winners());
        assertEquals(List.of(a.id(),c.id()),Finalists.decide(all,true).winners());
    }
}
