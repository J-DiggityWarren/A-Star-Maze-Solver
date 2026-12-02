import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

public class Drawer {

    static final int EXPLORED_COLOR = Color.RED.getRGB();  // red
    static final int PATH_COLOR = Color.GREEN.getRGB();  // green

    // red for everywhere A* looked, then green path on top
    // path can be null (no solution) then you just get the red
    static void drawResult(BufferedImage src, boolean[] explored, List<int[]> path, File out) throws IOException {
        int ROW = Globals.ROW, COL = Globals.COL;

        BufferedImage result = new BufferedImage(COL, ROW, BufferedImage.TYPE_INT_RGB);
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++)
                result.setRGB(c, r, src.getRGB(c, r) & 0xFFFFFF);

        // red (explored)
        for (int i = 0; i < explored.length; i++)
            if (explored[i]) result.setRGB(i % COL, i / COL, EXPLORED_COLOR);

        // green, thicker on big images or you cant see it
        if (path != null) {
            int radius = Math.max(1, Math.min(ROW, COL) / 300);
            for (int[] p : path) {
                for (int dr = -radius; dr <= radius; dr++) {
                    for (int dc = -radius; dc <= radius; dc++) {
                        int r = p[0] + dr, c = p[1] + dc;
                        if (r >= 0 && r < ROW && c >= 0 && c < COL) result.setRGB(c, r, PATH_COLOR);
                    }
                }
            }
        }
        ImageIO.write(result, "png", out);
    }
}