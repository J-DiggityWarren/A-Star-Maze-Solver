import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * A* maze solver that reads a maze from an image (single file or whole folder).
 *
 * Usage:
 *   java MazeSolver maze.png solved.png
 *   java MazeSolver maze.png solved.png startRow startCol endRow endCol
 *   java MazeSolver inputFolder outputFolder
 *
 * Image convention: dark pixels = walls, light pixels = open path.
 * If no start/end is given, the maze's bounding box is found (so white margins
 * around the maze are ignored) and the first and last gaps in that outline
 * are used as start and end.
 */
public class MazeSolver {

    static final int THRESHOLD = 160;            // brightness cutoff (0-255)
    static final int[] DR = { -1, 1, 0, 0 };      // 4-directional movement
    static final int[] DC = { 0, 0, 1, -1 };

    static int ROW, COL;
    static int boxTop, boxBottom, boxLeft, boxRight;   // bounding box of the walls

    // ---------- Image -> grid ----------

    /** Returns grid where 1 = open, 0 = wall. */
    static int[][] imageToGrid(BufferedImage img) {
        ROW = img.getHeight();
        COL = img.getWidth();
        int[][] grid = new int[ROW][COL];
        for (int r = 0; r < ROW; r++) {
            for (int c = 0; c < COL; c++) {
                int rgb = img.getRGB(c, r);
                int alpha = (rgb >> 24) & 0xFF;
                int red = (rgb >> 16) & 0xFF;
                int green = (rgb >> 8) & 0xFF;
                int blue = rgb & 0xFF;
                double brightness = 0.299 * red + 0.587 * green + 0.114 * blue;
                grid[r][c] = (alpha < 128 || brightness >= THRESHOLD) ? 1 : 0;
            }
        }
        return grid;
    }

    /** Finds the bounding box of all wall pixels. Returns false if there are no walls. */
    static boolean findBox(int[][] grid) {
        int top = ROW, bottom = -1, left = COL, right = -1;
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++)
                if (grid[r][c] == 0) {
                    top = Math.min(top, r); bottom = Math.max(bottom, r);
                    left = Math.min(left, c); right = Math.max(right, c);
                }
        if (bottom < 0) return false;
        boxTop = top; boxBottom = bottom; boxLeft = left; boxRight = right;
        return true;
    }

    /** Median length (in pixels) of runs of wall pixels, sampled along rows and columns. */
    static int wallThickness(int[][] grid) {
        List<Integer> runs = new ArrayList<>();
        int rowStep = Math.max(1, ROW / 100), colStep = Math.max(1, COL / 100);
        for (int r = 0; r < ROW; r += rowStep) {
            int len = 0;
            for (int c = 0; c < COL; c++) {
                if (grid[r][c] == 0) len++;
                else { if (len > 0) runs.add(len); len = 0; }
            }
            if (len > 0) runs.add(len);
        }
        for (int c = 0; c < COL; c += colStep) {
            int len = 0;
            for (int r = 0; r < ROW; r++) {
                if (grid[r][c] == 0) len++;
                else { if (len > 0) runs.add(len); len = 0; }
            }
            if (len > 0) runs.add(len);
        }
        if (runs.isEmpty()) return 1;
        Collections.sort(runs);
        return runs.get(runs.size() / 2);
    }

    /** Median width of corridors: open runs bounded by walls on both sides, inside the maze box. */
    static int corridorWidth(int[][] grid) {
        List<Integer> runs = new ArrayList<>();
        int rowStep = Math.max(1, (boxBottom - boxTop) / 100), colStep = Math.max(1, (boxRight - boxLeft) / 100);
        for (int r = boxTop; r <= boxBottom; r += rowStep) {
            int len = 0; boolean afterWall = false;
            for (int c = boxLeft; c <= boxRight; c++) {
                if (grid[r][c] == 0) { if (afterWall && len > 0) runs.add(len); len = 0; afterWall = true; }
                else len++;
            }
        }
        for (int c = boxLeft; c <= boxRight; c += colStep) {
            int len = 0; boolean afterWall = false;
            for (int r = boxTop; r <= boxBottom; r++) {
                if (grid[r][c] == 0) { if (afterWall && len > 0) runs.add(len); len = 0; afterWall = true; }
                else len++;
            }
        }
        if (runs.isEmpty()) return 0;
        Collections.sort(runs);
        return runs.get(runs.size() / 2);
    }

    /** Makes every wall 'rad' pixels thicker on all sides (also closes hairline gaps). */
    static int[][] dilateWalls(int[][] grid, int rad) {
        int[][] tmp = new int[ROW][COL];
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++) {
                tmp[r][c] = 1;
                for (int d = -rad; d <= rad; d++) {
                    int cc = c + d;
                    if (cc >= 0 && cc < COL && grid[r][cc] == 0) { tmp[r][c] = 0; break; }
                }
            }
        int[][] out = new int[ROW][COL];
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++) {
                out[r][c] = 1;
                for (int d = -rad; d <= rad; d++) {
                    int rr = r + d;
                    if (rr >= 0 && rr < ROW && tmp[rr][c] == 0) { out[r][c] = 0; break; }
                }
            }
        return out;
    }

    /**
     * Finds the maze's entrances/exits along the outline of the wall bounding box
     * (call findBox first). Consecutive open pixels are merged into one gap, and gaps
     * narrower than minGap pixels are treated as noise and ignored. Each gap is
     * represented by its middle pixel.
     */
    static List<int[]> findOpenings(int[][] grid, int minGap) {
        int top = boxTop, bottom = boxBottom, left = boxLeft, right = boxRight;

        // Walk the outline: top (L->R), right (T->B), bottom (R->L), left (B->T)
        List<int[]> outline = new ArrayList<>();
        for (int c = left; c <= right; c++) outline.add(new int[] { top, c });
        for (int r = top + 1; r <= bottom; r++) outline.add(new int[] { r, right });
        for (int c = right - 1; c >= left; c--) outline.add(new int[] { bottom, c });
        for (int r = bottom - 1; r > top; r--) outline.add(new int[] { r, left });

        List<int[]> gaps = new ArrayList<>();
        List<int[]> run = new ArrayList<>();
        for (int[] p : outline) {
            if (grid[p[0]][p[1]] == 1) {
                run.add(p);
            } else {
                if (run.size() >= minGap) gaps.add(run.get(run.size() / 2));
                run.clear();
            }
        }
        if (run.size() >= minGap) gaps.add(run.get(run.size() / 2));
        return gaps;
    }

    /**
     * Turns everything outside the maze's bounding box into wall, so the solver can't
     * "cheat" by walking around the outside of the maze through the white margin.
     * Call after findOpenings().
     */
    static void maskOutsideBox(int[][] grid) {
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++)
                if (r < boxTop || r > boxBottom || c < boxLeft || c > boxRight)
                    grid[r][c] = 0;
    }

    // ---------- A* ----------

    static int manhattan(int r, int c, int destR, int destC) {
        return Math.abs(r - destR) + Math.abs(c - destC);
    }

    /** Returns the path as a list of {row, col}, or null if none exists. */
    static List<int[]> aStar(int[][] grid, int srcR, int srcC, int destR, int destC) {
        int n = ROW * COL;
        int[] g = new int[n];
        int[] parent = new int[n];
        boolean[] closed = new boolean[n];
        Arrays.fill(g, Integer.MAX_VALUE);
        Arrays.fill(parent, -1);

        PriorityQueue<int[]> open = new PriorityQueue<>((a, b) -> Integer.compare(a[0], b[0]));

        int start = srcR * COL + srcC;
        int goal = destR * COL + destC;
        g[start] = 0;
        parent[start] = start;
        open.offer(new int[] { manhattan(srcR, srcC, destR, destC), start });

        while (!open.isEmpty()) {
            int cur = open.poll()[1];
            if (closed[cur]) continue;
            closed[cur] = true;

            if (cur == goal) return reconstruct(parent, goal);

            int r = cur / COL, c = cur % COL;
            for (int d = 0; d < 4; d++) {
                int nr = r + DR[d], nc = c + DC[d];
                if (nr < 0 || nr >= ROW || nc < 0 || nc >= COL) continue;
                if (grid[nr][nc] == 0) continue;
                int ni = nr * COL + nc;
                if (closed[ni]) continue;

                int gNew = g[cur] + 1;
                if (gNew < g[ni]) {
                    g[ni] = gNew;
                    parent[ni] = cur;
                    open.offer(new int[] { gNew + manhattan(nr, nc, destR, destC), ni });
                }
            }
        }
        return null;
    }

    static List<int[]> reconstruct(int[] parent, int goal) {
        LinkedList<int[]> path = new LinkedList<>();
        int cur = goal;
        while (parent[cur] != cur) {
            path.addFirst(new int[] { cur / COL, cur % COL });
            cur = parent[cur];
        }
        path.addFirst(new int[] { cur / COL, cur % COL });
        return path;
    }

    // ---------- Output ----------

    /** Draws the path in red. The line gets thicker on bigger images so it stays visible. */
    static void drawPath(BufferedImage src, List<int[]> path, File out) throws IOException {
        BufferedImage result = new BufferedImage(COL, ROW, BufferedImage.TYPE_INT_RGB);
        for (int r = 0; r < ROW; r++)
            for (int c = 0; c < COL; c++)
                result.setRGB(c, r, src.getRGB(c, r) & 0xFFFFFF);

        int radius = Math.max(1, Math.min(ROW, COL) / 300);
        int red = Color.RED.getRGB();
        for (int[] p : path) {
            for (int dr = -radius; dr <= radius; dr++) {
                for (int dc = -radius; dc <= radius; dc++) {
                    int r = p[0] + dr, c = p[1] + dc;
                    if (r >= 0 && r < ROW && c >= 0 && c < COL) result.setRGB(c, r, red);
                }
            }
        }
        ImageIO.write(result, "png", out);
    }

    // ---------- Helper to solve one file ----------
    static void solveFile(File inFile, File outFile, int[] customCoords) throws IOException {
        BufferedImage img = ImageIO.read(inFile);
        if (img == null) {
            System.out.println("[" + inFile.getName() + "] Could not read image.");
            return;
        }
        int[][] grid = imageToGrid(img);
        if (!findBox(grid)) {
            System.out.println("[" + inFile.getName() + "] Error: no walls found (image all light?). "
                    + "Check THRESHOLD or whether walls are light on a dark background.");
            return;
        }

        // Thin-line mazes (walls only a few pixels wide) get thickened a little. That closes
        // anti-aliasing specks in the outline and keeps the solution line off the walls.
        int thickness = wallThickness(grid);
        int rad = 0;
        if (thickness <= 6) {
            // Thicken by ~1/6 of a corridor's width (3-12 px) so the path stays near the middle.
            int corridor = corridorWidth(grid);
            rad = Math.max(3, Math.min(12, corridor / 6));
            grid = dilateWalls(grid, rad);
            System.out.println("[" + inFile.getName() + "] Thin walls (~" + thickness + " px), corridors ~"
                    + corridor + " px: thickening walls by " + rad + " px");
        }
        List<int[]> openings = findOpenings(grid, rad > 0 ? 5 : 1);

        // Keep the search inside the maze so it can't walk around the outside.
        maskOutsideBox(grid);

        int sr, sc, er, ec;
        if (customCoords != null) {
            sr = customCoords[0]; sc = customCoords[1];
            er = customCoords[2]; ec = customCoords[3];
        } else {
            if (openings.size() < 2) {
                System.out.println("[" + inFile.getName() + "] Error: found " + openings.size()
                        + " opening(s) in the maze outline, need 2. Pass start/end coordinates explicitly.");
                return;
            }
            int[] a = openings.get(0), b = openings.get(openings.size() - 1);
            sr = a[0]; sc = a[1]; er = b[0]; ec = b[1];
            System.out.println("[" + inFile.getName() + "] Found " + openings.size() + " openings; using start=("
                    + sr + "," + sc + ") end=(" + er + "," + ec + ")");
        }
        if (sr < 0 || sr >= ROW || sc < 0 || sc >= COL || er < 0 || er >= ROW || ec < 0 || ec >= COL) {
            System.out.println("[" + inFile.getName() + "] Error: Start or end outside image.");
            return;
        }
        if (grid[sr][sc] == 0 || grid[er][ec] == 0) {
            System.out.println("[" + inFile.getName() + "] Error: Start or end is on a wall.");
            return;
        }
        long startTime = System.nanoTime();
        List<int[]> path = aStar(grid, sr, sc, er, ec);
        double ms = (System.nanoTime() - startTime) / 1_000_000.0;

        if (path == null) {
            System.out.printf("[%s] No path exists! (%.2f ms)%n", inFile.getName(), ms);
            return;
        }
        drawPath(img, path, outFile);
        System.out.printf("[%s] Solved! Length: %d px | Time: %.2f ms -> %s%n",
                inFile.getName(), path.size(), ms, outFile.getPath());
    }

    // ---------- Main ----------
    public static void main(String[] args) throws IOException {
        // No arguments: solve maze.png, maze1.png, maze2.png -> solved.png, solved1.png, solved2.png
        if (args.length == 0) {
            String[] suffixes = { "", "1", "2" };
            for (String suffix : suffixes) {
                File in = new File("maze" + suffix + ".png");
                File out = new File("solved" + suffix + ".png");
                if (!in.exists()) {
                    System.out.println("[" + in.getName() + "] Not found in " + in.getAbsoluteFile().getParent() + ", skipping.");
                    continue;
                }
                solveFile(in, out, null);
            }
            return;
        }
        if (args.length != 2 && args.length != 6) {
            System.out.println("Usage: java MazeSolver   (no arguments: solves maze.png, maze1.png, maze2.png)");
            System.out.println("   or: java MazeSolver <inputFileOrDir> <outputFileOrDir> [startRow startCol endRow endCol]");
            return;
        }
        File input = new File(args[0]);
        File output = new File(args[1]);

        if (input.isDirectory()) {
            output.mkdirs();
            File[] files = input.listFiles((dir, name) -> {
                String lower = name.toLowerCase();
                return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".bmp");
            });
            if (files == null || files.length == 0) {
                System.out.println("No image files found in " + input.getPath());
                return;
            }
            Arrays.sort(files);
            System.out.println("Batch solving " + files.length + " mazes...\n");
            for (File f : files) {
                solveFile(f, new File(output, "solved_" + f.getName()), null);
            }
        } else {
            int[] coords = null;
            if (args.length == 6) {
                coords = new int[] {
                    Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5])
                };
            }
            solveFile(input, output, coords);
        }
    }
}