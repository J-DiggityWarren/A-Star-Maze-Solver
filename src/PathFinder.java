import java.util.*;

public class PathFinder {

    static int manhattan(int r, int c, int destR, int destC) {
        return Math.abs(r - destR) + Math.abs(c - destC);
    }

    // A* . returns list of {row, col} or null if theres no way through
    // also fills Globals.explored with every pixel it looked at
    static List<int[]> aStar(int[][] grid, int srcR, int srcC, int destR, int destC) {
        int ROW = Globals.ROW, COL = Globals.COL;
        int n = ROW * COL;

        int[] g = new int[n];
        int[] parent = new int[n];
        boolean[] closed = new boolean[n];
        Globals.explored = closed;   // closed = explored, same thing so just reuse it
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

            if (cur == goal) return reconstruct(parent, goal, COL);

            int r = cur / COL, c = cur % COL;
            for (int d = 0; d < 4; d++) {
                int nr = r + Globals.DR[d];
                int nc = c + Globals.DC[d];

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
        return null;  // ran out of stuff to check
    }

    // walk back from the goal using parent[] to build the path
    static List<int[]> reconstruct(int[] parent, int goal, int COL) {
        LinkedList<int[]> path = new LinkedList<>();
        int cur = goal;
        while (parent[cur] != cur) {
            path.addFirst(new int[] { cur / COL, cur % COL });
            cur = parent[cur];
        }
        path.addFirst(new int[] { cur / COL, cur % COL });  // the start
        return path;
    }
}