package kr.fhmc.battleroyale.game;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class StartRosterTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), late = UUID.randomUUID();
    private final GameManager.StartRoster roster = new GameManager.StartRoster(List.of(a, b), 2);

    @Test void lateJoinCannotReplaceDisconnectedParticipant() {
        assertTrue(roster.eligible(Set.of(a, late)::contains).isEmpty());
    }

    @Test void reconnectRestoresOriginalRosterOnly() {
        assertTrue(roster.eligible(a::equals).isEmpty());
        assertEquals(List.of(a, b), roster.eligible(Set.of(a, b, late)::contains));
    }

    @Test void respectsConfiguredMinimum() {
        var solo = new GameManager.StartRoster(List.of(a, b), 1);
        assertEquals(List.of(b), solo.eligible(b::equals));
        assertTrue(solo.eligible(id -> false).isEmpty());
    }
}
