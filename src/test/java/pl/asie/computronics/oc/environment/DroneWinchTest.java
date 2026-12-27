package pl.asie.computronics.oc.environment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DroneWinchTest {
    @Test
    void movementKeepsCableInRange() {
        assertEquals(16, EnvironmentDroneWinch.adjustLength(10, 10, true));
        assertEquals(0, EnvironmentDroneWinch.adjustLength(2, 10, false));
        assertEquals(3, EnvironmentDroneWinch.adjustLength(3, -5, false));
        assertEquals(4.5, EnvironmentDroneWinch.adjustLength(3, 1.5, true));
    }

    @Test
    void nonFiniteMovementCannotPoisonHookCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> EnvironmentDroneWinch.adjustLength(10, Double.NaN, false));
        assertThrows(IllegalArgumentException.class, () -> EnvironmentDroneWinch.adjustLength(10, Double.POSITIVE_INFINITY, true));
    }
}
