import java.util.*;

// random helper stuff for cleaning up the grid and finding start/end

public class MazeStuff {

    // box around all the wall pixels, false if theres no walls at all
    static boolean findBox(int[][] grid) {
        int top = Globals.ROW, bottom = -1, left = Globals.COL, right = -1;
        for (int r = 0; r < Globals.ROW; r++)
            for (int c = 0; c < Globals.COL; c++)
                if (grid[r][c] == 0) {
                    top = Math.min(top, r);
                    bottom = Math.max(bottom, r);
                    left = Math.min(left, c);
                    right = Math.max(right, c);
                }
        if (bottom < 0) return false;

        Globals.boxTop = top;
        Globals.boxBottom = bottom;
        Globals.boxLeft = left;
        Globals.boxRight = right;
        return true;
    }

    // how thick are the walls (median run of wall pixels)
    static int wallThickness(int[][] grid) {
        List<Integer> runs = new ArrayList<>();
        int rowStep = Math.max(1, Globals.ROW / 100);
        int colStep = Math.max(1, Globals.COL / 100);

        for (int r = 0; r < Globals.ROW; r += rowStep) {
            int len = 0;
            for (int c = 0; c < Globals.COL; c++) {
                if (grid[r][c] == 0) len++;
                else { if (len > 0) runs.add(len); len = 0; }
            }
            if (len > 0) runs.add(len);
        }
        for (int c = 0; c < Globals.COL; c += colStep) {
            int len = 0;
            for (int r = 0; r < Globals.ROW; r++) {
                if (grid[r][c] == 0) len++;
                else { if (len > 0) runs.add(len); len = 0; }
            }
            if (len > 0) runs.add(len);
        }
        if (runs.isEmpty()) return 1;
        Collections.sort(runs);
        return runs.get(runs.size() / 2);
    }

    // same idea but for the open hallways between walls
    static int corridorWidth(int[][] grid) {
        List<Integer> runs = new ArrayList<>();
        int rowStep = Math.max(1, (Globals.boxBottom - Globals.boxTop) / 100);
        int colStep = Math.max(1, (Globals.boxRight - Globals.boxLeft) / 100);

        for (int r = Globals.boxTop; r <= Globals.boxBottom; r += rowStep) {
            int len = 0;
            boolean afterWall = false;
            for (int c = Globals.boxLeft; c <= Globals.boxRight; c++) {
                if (grid[r][c] == 0) {
                    if (afterWall && len > 0) runs.add(len);
                    len = 0;
                    afterWall = true;
                } else len++;
            }
        }
        for (int c = Globals.boxLeft; c <= Globals.boxRight; c += colStep) {
            int len = 0;
            boolean afterWall = false;
            for (int r = Globals.boxTop; r <= Globals.boxBottom; r++) {
                if (grid[r][c] == 0) {
                    if (afterWall && len > 0) runs.add(len);
                    len = 0;
                    afterWall = true;
                } else len++;
            }
        }
        if (runs.isEmpty()) return 0;
        Collections.sort(runs);
        return runs.get(runs.size() / 2);
    }

    // fatten the walls by rad pixels (does horizontal then vertical)
    static int[][] dilateWalls(int[][] grid, int rad) {
        int[][] tmp = new int[Globals.ROW][Globals.COL];
        for (int r = 0; r < Globals.ROW; r++)
            for (int c = 0; c < Globals.COL; c++) {
                tmp[r][c] = 1;
                for (int d = -rad; d <= rad; d++) {
                    int cc = c + d;
                    if (cc >= 0 && cc < Globals.COL && grid[r][cc] == 0) { tmp[r][c] = 0; break; }
                }
            }

        int[][] out = new int[Globals.ROW][Globals.COL];
        for (int r = 0; r < Globals.ROW; r++)
            for (int c = 0; c < Globals.COL; c++) {
                out[r][c] = 1;
                for (int d = -rad; d <= rad; d++) {
                    int rr = r + d;
                    if (rr >= 0 && rr < Globals.ROW && tmp[rr][c] == 0) { out[r][c] = 0; break; }
                }
            }
        return out;
    }

    // walk around the edge of the box and find the gaps (entrances)
    // gaps smaller than minGap are just noise, ignore them
    static List<int[]> findOpenings(int[][] grid, int minGap) {
        int top = Globals.boxTop, bottom = Globals.boxBottom;
        int left = Globals.boxLeft, right = Globals.boxRight;

        // top L->R, right T->B, bottom R->L, left B->T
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
                if (run.size() >= minGap) gaps.add(run.get(run.size() / 2));  // middle of the gap
                run.clear();
            }
        }
        if (run.size() >= minGap) gaps.add(run.get(run.size() / 2));

        return gaps;
    }

    // make everything outside the box a wall so we cant walk around the maze
    // (do this AFTER findOpenings)
    static void maskOutsideBox(int[][] grid) {
        for (int r = 0; r < Globals.ROW; r++)
            for (int c = 0; c < Globals.COL; c++)
                if (r < Globals.boxTop || r > Globals.boxBottom || c < Globals.boxLeft || c > Globals.boxRight)
                    grid[r][c] = 0;
    }
}
