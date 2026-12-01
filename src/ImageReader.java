import java.awt.image.BufferedImage;

public class ImageReader {

    // turns the image into a grid. 1 = open, 0 = wall
    static int[][] imageToGrid(BufferedImage img) {
        Globals.ROW = img.getHeight();
        Globals.COL = img.getWidth();
        int[][] grid = new int[Globals.ROW][Globals.COL];

        for (int r = 0; r < Globals.ROW; r++) {
            for (int c = 0; c < Globals.COL; c++) {
                int rgb = img.getRGB(c, r);
                int alpha = (rgb >> 24) & 0xFF;
                int red = (rgb >> 16) & 0xFF;
                int green = (rgb >> 8) & 0xFF;
                int blue = rgb & 0xFF;

                double bright = 0.299 * red + 0.587 * green + 0.114 * blue;

                // see through pixels count as open
                if (alpha < 128 || bright >= Globals.THRESHOLD) {
                    grid[r][c] = 1;
                } else {
                    grid[r][c] = 0;
                }
            }
        }
        // System.out.println("grid is " + Globals.COL + " x " + Globals.ROW);
        return grid;
    }
}
