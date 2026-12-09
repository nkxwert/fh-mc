package kr.fhmc.battleroyale.game.phase;

import org.bukkit.Location;
import org.bukkit.WorldBorder;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BorderDistanceTest {

    /** 중심 (0.5, 0.5), 한 변 size인 자기장 */
    private static WorldBorder border(double size) {
        return (WorldBorder) Proxy.newProxyInstance(WorldBorder.class.getClassLoader(), new Class<?>[]{WorldBorder.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getSize" -> size;
                    case "getCenter" -> new Location(null, 0.5, 0, 0.5);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void 안쪽이면_0() {
        assertEquals(0, KillPhase.distanceOutside(border(100), new Location(null, 10, 64, -20)));
        assertEquals(0, KillPhase.distanceOutside(border(100), new Location(null, 50.5, 64, 0)));
    }

    @Test
    void 밖으로_나간_거리는_더_먼_축_기준() {
        assertEquals(10, KillPhase.distanceOutside(border(100), new Location(null, 60.5, 64, 0)), 1e-9);
        assertEquals(25, KillPhase.distanceOutside(border(100), new Location(null, 60.5, 64, -74.5)), 1e-9);
    }
}
