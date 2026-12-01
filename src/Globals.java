// all the shared stuff is here so every file can see it

public class Globals {
    static final int THRESHOLD = 160;       // brightness cutoff, below = wall
    static final int[] DR = { -1, 1, 0, 0 };  // up down right left
    static final int[] DC = { 0, 0, 1, -1 };

    static int ROW, COL;
    static int boxTop, boxBottom, boxLeft, boxRight;  // box around the walls

    static boolean[] explored;   // A* fills this in, true = it looked at that pixel
}
