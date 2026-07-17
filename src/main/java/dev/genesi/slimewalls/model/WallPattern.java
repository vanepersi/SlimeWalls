package dev.genesi.slimewalls.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A wall hole pattern. {@code true} = solid slime cell.
 */
public final class WallPattern {

    private final String id;
    private final int weight;
    private final List<String> tags;
    private final boolean[][] solids; // [row from top][col]
    private final int width;
    private final int height;

    public WallPattern(String id, int weight, List<String> tags, boolean[][] solids) {
        this.id = id;
        this.weight = Math.max(1, weight);
        this.tags = tags == null ? List.of() : List.copyOf(tags);
        this.solids = solids;
        this.height = solids.length;
        this.width = solids.length == 0 ? 0 : solids[0].length;
    }

    public String getId() {
        return id;
    }

    public int getWeight() {
        return weight;
    }

    public List<String> getTags() {
        return tags;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isSolid(int row, int col) {
        if (row < 0 || row >= height || col < 0 || col >= width) {
            return true;
        }
        return solids[row][col];
    }

    /**
     * Fit this pattern into a target width/height by centering and cropping/padding with solids.
     */
    public boolean[][] fit(int targetWidth, int targetHeight) {
        boolean[][] out = new boolean[targetHeight][targetWidth];
        int srcStartRow = Math.max(0, (height - targetHeight) / 2);
        int srcStartCol = Math.max(0, (width - targetWidth) / 2);
        int dstStartRow = Math.max(0, (targetHeight - height) / 2);
        int dstStartCol = Math.max(0, (targetWidth - width) / 2);

        for (int r = 0; r < targetHeight; r++) {
            for (int c = 0; c < targetWidth; c++) {
                int sr = r - dstStartRow + srcStartRow;
                int sc = c - dstStartCol + srcStartCol;
                if (sr >= 0 && sr < height && sc >= 0 && sc < width) {
                    out[r][c] = solids[sr][sc];
                } else {
                    out[r][c] = true;
                }
            }
        }
        return out;
    }

    public static WallPattern fromRows(String id, int weight, List<String> tags, List<String> rows) {
        if (rows == null || rows.isEmpty()) {
            return new WallPattern(id, weight, tags, new boolean[0][0]);
        }
        int w = 0;
        for (String row : rows) {
            w = Math.max(w, row.length());
        }
        boolean[][] solids = new boolean[rows.size()][w];
        for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            for (int c = 0; c < w; c++) {
                char ch = c < row.length() ? row.charAt(c) : '#';
                solids[r][c] = ch != ' ' && ch != '.' && ch != 'o' && ch != 'O';
            }
        }
        return new WallPattern(id, weight, tags, solids);
    }

    public static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>();
        for (String tag : tags) {
            if (tag != null && !tag.isBlank()) {
                out.add(tag.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }
}
