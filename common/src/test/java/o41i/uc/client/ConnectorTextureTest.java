package o41i.uc.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the actual packaged textures, not just the direction calculation. */
class ConnectorTextureTest {
    private static final String ROOT = "/assets/universal_conduits/textures/block/";

    @Test
    @DisplayName("Both connector marker textures are readable 16x16 cutout sprites with visible ink and transparent borders")
    void bothMarkersAreSixteenPixelCutoutSprites() throws IOException {
        for (String name : new String[]{"connector_arrow", "connector_disabled"}) {
            BufferedImage image = load(name);
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            boolean hasInk = false;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    assertTrue(alpha == 0 || alpha == 255, "Cutout marker must have binary alpha");
                    hasInk |= alpha == 255;
                    if (x == 0 || x == 15 || y == 0 || y == 15) assertEquals(0, alpha);
                }
            }
            assertTrue(hasInk);
        }
    }

    @Test
    @DisplayName("The arrow texture has a broad head toward decreasing V and a narrower visible shaft toward increasing V")
    void arrowPointsTowardDecreasingV() throws IOException {
        BufferedImage arrow = load("connector_arrow");
        // A broad white head at low V and a narrow shaft at high V. The renderer
        // reverses V when a positive-coordinate direction is needed.
        assertTrue(brightPixels(arrow, 6) > brightPixels(arrow, 11));
        assertTrue(brightPixels(arrow, 11) > 0);
        assertTrue(isBright(arrow.getRGB(8, 3)));
        assertFalse(isBright(arrow.getRGB(4, 11)));
    }

    @Test
    @DisplayName("The disabled connector marker displays two crossing diagonals without an arrow-shaped tip")
    void disabledMarkerHasTwoCrossingDiagonalsNotAnArrow() throws IOException {
        BufferedImage cross = load("connector_disabled");
        assertTrue(isBright(cross.getRGB(5, 5)));
        assertTrue(isBright(cross.getRGB(10, 5)));
        assertTrue(isBright(cross.getRGB(5, 10)));
        assertTrue(isBright(cross.getRGB(10, 10)));
        assertFalse(isBright(cross.getRGB(8, 2)));
    }

    private static BufferedImage load(String name) throws IOException {
        try (var stream = ConnectorTextureTest.class.getResourceAsStream(ROOT + name + ".png")) {
            assertNotNull(stream, "Missing block atlas texture: " + name);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "Unreadable PNG: " + name);
            return image;
        }
    }

    private static int brightPixels(BufferedImage image, int y) {
        int count = 0;
        for (int x = 0; x < image.getWidth(); x++) if (isBright(image.getRGB(x, y))) count++;
        return count;
    }

    private static boolean isBright(int argb) {
        return (argb >>> 24) == 255 && ((argb >>> 16) & 255) > 180;
    }
}
