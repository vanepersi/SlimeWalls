package dev.genesi.slimewalls;

import dev.genesi.slimewalls.model.WallPattern;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WallPatternTest {

    @Test
    void fromRowsTreatsSpacesAsHoles() {
        WallPattern pattern = WallPattern.fromRows("test", 1, List.of("stand"), List.of(
                "###",
                "# #",
                "###"
        ));
        assertEquals(3, pattern.getWidth());
        assertEquals(3, pattern.getHeight());
        assertTrue(pattern.isSolid(0, 0));
        assertFalse(pattern.isSolid(1, 1));
    }

    @Test
    void fitCentersAndPadsWithSolids() {
        WallPattern pattern = WallPattern.fromRows("small", 1, List.of(), List.of(
                "# #",
                "   ",
                "# #"
        ));
        boolean[][] fitted = pattern.fit(5, 5);
        assertEquals(5, fitted.length);
        assertEquals(5, fitted[0].length);
        // Center cell of original empty row should remain a hole when centered
        assertFalse(fitted[2][2]);
        // Corners padded solid
        assertTrue(fitted[0][0]);
        assertTrue(fitted[0][4]);
    }
}
