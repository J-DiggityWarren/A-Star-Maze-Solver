import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.UIManager;

public class Main {

    public static void main(String[] args) throws IOException {

        // no args = popup so you can pick a file or folder (no terminal needed)
        if (args.length == 0) {
            File input = chooseInput();
            if (input == null) {
                System.out.println("Nothing picked");
                System.exit(0);
            }

            File output;
            if (input.isDirectory()) {
                output = new File(input, "solved");
            } else {
                output = new File(input.getParentFile(), solvedName(input.getName()));
            }
            run(input, output, null);
            System.exit(0);  // swing keeps the program alive otherwise
        }

        // old terminal way still works
        if (args.length != 2 && args.length != 6) {
            System.out.println("Usage: java Main   (no args = file picker)");
            System.out.println("   or: java Main <in> <out> [startRow startCol endRow endCol]");
            return;
        }

        int[] coords = null;
        if (args.length == 6) {
            coords = new int[] {
                    Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4]), Integer.parseInt(args[5])
            };
        }
        run(new File(args[0]), new File(args[1]), coords);
    }

    // does one image or a whole folder
    static void run(File input, File output, int[] coords) throws IOException {
        if (input.isDirectory()) {
            output.mkdirs();
            File[] files = input.listFiles((dir, name) -> isImage(name));
            if (files == null || files.length == 0) {
                System.out.println("No images in " + input.getPath());
                return;
            }
            Arrays.sort(files);
            System.out.println("Doing " + files.length + " mazes...\n");
            for (File f : files) {
                solveFile(f, new File(output, solvedName(f.getName())), null);
            }
        } else {
            solveFile(input, output, coords);
        }
    }

    // the main thing, calls all the other files
    static void solveFile(File inFile, File outFile, int[] customCoords) throws IOException {
        String name = "[" + inFile.getName() + "] ";

        BufferedImage img = ImageIO.read(inFile);
        if (img == null) {
            System.out.println(name + "Cant read that image");
            return;
        }

        int[][] grid = ImageReader.imageToGrid(img);

        if (!MazeStuff.findBox(grid)) {
            System.out.println(name + "No walls found. Might be too light? try changing THRESHOLD in Globals");
            return;
        }

        // skinny walls get fattened a bit, helps with blurry edges
        // and keeps the red line away from the walls
        // show how it works without the if
        int thickness = MazeStuff.wallThickness(grid);
        int rad = 0;
        if (thickness <= 6) {
            int corridor = MazeStuff.corridorWidth(grid);
            rad = Math.max(3, Math.min(12, corridor / 6));
            grid = MazeStuff.dilateWalls(grid, rad);
            System.out.println(name + "Thin walls (~" + thickness + "px), corridors ~" + corridor
                    + "px, fattening walls by " + rad);
        }

        List<int[]> openings = MazeStuff.findOpenings(grid, rad > 0 ? 5 : 1);

        // now block off the outside
        MazeStuff.maskOutsideBox(grid);

        int sr, sc, er, ec;
        if (customCoords != null) {
            sr = customCoords[0]; sc = customCoords[1];
            er = customCoords[2]; ec = customCoords[3];
        } else {
            if (openings.size() < 2) {
                System.out.println(name + "Only found " + openings.size() + " opening(s), need 2. Give start/end by hand.");
                return;
            }
            int[] a = openings.get(0);
            int[] b = openings.get(openings.size() - 1);
            sr = a[0]; sc = a[1];
            er = b[0]; ec = b[1];
            System.out.println(name + "Found " + openings.size() + " openings, start=(" + sr + "," + sc
                    + ") end=(" + er + "," + ec + ")");
        }

        if (sr < 0 || sr >= Globals.ROW || sc < 0 || sc >= Globals.COL
                || er < 0 || er >= Globals.ROW || ec < 0 || ec >= Globals.COL) {
            System.out.println(name + "Start or end is outside the image");
            return;
        }
        if (grid[sr][sc] == 0 || grid[er][ec] == 0) {
            System.out.println(name + "Start or end is sitting on a wall");
            return;
        }

        long t = System.nanoTime();
        List<int[]> path = PathFinder.aStar(grid, sr, sc, er, ec);
        double ms = (System.nanoTime() - t) / 1_000_000.0;

        int count = 0;
        for (boolean b : Globals.explored) if (b) count++;

        // save it even if it failed, the blue shows where it got stuck
        Drawer.drawResult(img, Globals.explored, path, outFile);

        if (path == null) {
            System.out.printf("%sNo path! Explored %d px (%.2f ms) -> %s%n", name, count, ms, outFile.getPath());
        } else {
            System.out.printf("%sSolved! Path: %d px | Explored: %d px | %.2f ms -> %s%n",
                    name, path.size(), count, ms, outFile.getPath());
        }
    }

    static boolean isImage(String name) {
        String s = name.toLowerCase();
        return s.endsWith(".png") || s.endsWith(".jpg") || s.endsWith(".jpeg") || s.endsWith(".bmp");
    }

    // maze.jpg -> solved_maze.png (always png)
    static String solvedName(String inputName) {
        int dot = inputName.lastIndexOf('.');
        String base = dot > 0 ? inputName.substring(0, dot) : inputName;
        return "solved_" + base + ".png";
    }

    // popup to pick a file or folder, null if you cancel
    static File chooseInput() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception e) { }

        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.dir")));
        chooser.setDialogTitle("Pick a maze image or a folder of them");
        chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        chooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
            public boolean accept(File f) { return f.isDirectory() || isImage(f.getName()); }
            public String getDescription() { return "Images or folders"; }
        });

        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null;
        return chooser.getSelectedFile();
    }
}