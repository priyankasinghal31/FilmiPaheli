package com.filmipaheli.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Builds a word search grid. The same words and seed always give the same grid. Plain Java, no Android classes. */
final class WordSearchGen {

    static final class Placement {
        final String word;
        final int row, col, dRow, dCol;

        Placement(String word, int row, int col, int dRow, int dCol) {
            this.word = word;
            this.row = row;
            this.col = col;
            this.dRow = dRow;
            this.dCol = dCol;
        }

        int rowAt(int i) {
            return row + dRow * i;
        }

        int colAt(int i) {
            return col + dCol * i;
        }
    }

    static final class Result {
        final char[][] grid;
        final List<Placement> placements;

        Result(char[][] grid, List<Placement> placements) {
            this.grid = grid;
            this.placements = placements;
        }
    }

    /** Right, down, down-right, up-right, then the four reversed ones. */
    private static final int[][] DIRS = {{0, 1}, {1, 0}, {1, 1}, {-1, 1}, {0, -1}, {-1, 0}, {-1, -1}, {1, -1}};

    private WordSearchGen() {
    }

    /** How many directions are used: easy levels only read right or down, later ones add diagonals and backwards. */
    static int directionsFor(int level) {
        if (level <= 12) return 2;
        if (level <= 30) return 4;
        return 8;
    }

    static Result generate(List<String> words, int size, int dirCount, long seed) {
        List<String> order = new ArrayList<>(words);
        Collections.sort(order, (a, b) -> b.length() - a.length());
        for (int attempt = 0; attempt < 200; attempt++) {
            Random rnd = new Random(seed * 1000003L + attempt);
            char[][] grid = new char[size][size];
            List<Placement> placed = new ArrayList<>();
            boolean ok = true;
            for (String w : order) {
                Placement p = place(grid, w, size, dirCount, rnd);
                if (p == null) {
                    ok = false;
                    break;
                }
                placed.add(p);
            }
            if (!ok) continue;
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    if (grid[r][c] == 0) grid[r][c] = (char) ('A' + rnd.nextInt(26));
                }
            }
            return new Result(grid, placed);
        }
        throw new IllegalStateException("could not place " + words);
    }

    private static Placement place(char[][] grid, String w, int size, int dirCount, Random rnd) {
        for (int t = 0; t < 400; t++) {
            int[] d = DIRS[rnd.nextInt(dirCount)];
            int r = rnd.nextInt(size), c = rnd.nextInt(size);
            int er = r + d[0] * (w.length() - 1), ec = c + d[1] * (w.length() - 1);
            if (er < 0 || er >= size || ec < 0 || ec >= size) continue;
            boolean fits = true;
            for (int i = 0; i < w.length() && fits; i++) {
                char g = grid[r + d[0] * i][c + d[1] * i];
                fits = g == 0 || g == w.charAt(i);
            }
            if (!fits) continue;
            for (int i = 0; i < w.length(); i++) grid[r + d[0] * i][c + d[1] * i] = w.charAt(i);
            return new Placement(w, r, c, d[0], d[1]);
        }
        return null;
    }
}
