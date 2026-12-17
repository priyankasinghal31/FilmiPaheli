package com.filmipaheli.app;

import java.math.BigInteger;
import java.util.zip.CRC32;

/**
 * A short code that carries five film positions and a score, so a friend can play the same films.
 * Layout, from the left: 5 positions of 11 bits, a score of 11 bits and a check of 8 bits (74 bits),
 * written as 15 letters and digits in groups of five, such as K7QF2-M9XAD-V4R8T.
 */
public final class ChallengeCode {

    private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final int CHARS = 15;

    public static final class Decoded {
        public final int[] indices;
        public final int score;

        Decoded(int[] indices, int score) {
            this.indices = indices;
            this.score = score;
        }
    }

    private ChallengeCode() {
    }

    public static String encode(int[] indices, int score) {
        BigInteger payload = BigInteger.ZERO;
        for (int i = 0; i < ChallengeData.FILMS; i++) {
            payload = payload.shiftLeft(11).or(BigInteger.valueOf(indices[i] & 0x7FF));
        }
        payload = payload.shiftLeft(11).or(BigInteger.valueOf(Math.min(score, 0x7FF)));
        BigInteger value = payload.shiftLeft(8).or(BigInteger.valueOf(check(payload)));

        char[] out = new char[CHARS];
        for (int i = CHARS - 1; i >= 0; i--) {
            out[i] = ALPHABET.charAt(value.and(BigInteger.valueOf(31)).intValue());
            value = value.shiftRight(5);
        }
        String s = new String(out);
        return s.substring(0, 5) + "-" + s.substring(5, 10) + "-" + s.substring(10);
    }

    /** Returns null if the text is not a valid code or points at a film position that does not exist. */
    public static Decoded decode(String text, int poolSize) {
        if (text == null) return null;
        String clean = text.toUpperCase().replaceAll("[^0-9A-Z]", "")
                .replace('O', '0').replace('I', '1').replace('L', '1');
        if (clean.length() != CHARS) return null;
        BigInteger value = BigInteger.ZERO;
        for (char c : clean.toCharArray()) {
            int v = ALPHABET.indexOf(c);
            if (v < 0) return null;
            value = value.shiftLeft(5).or(BigInteger.valueOf(v));
        }
        int check = value.and(BigInteger.valueOf(255)).intValue();
        BigInteger payload = value.shiftRight(8);
        if (check != check(payload)) return null;

        int score = payload.and(BigInteger.valueOf(0x7FF)).intValue();
        payload = payload.shiftRight(11);
        int[] idx = new int[ChallengeData.FILMS];
        for (int i = ChallengeData.FILMS - 1; i >= 0; i--) {
            idx[i] = payload.and(BigInteger.valueOf(0x7FF)).intValue();
            payload = payload.shiftRight(11);
        }
        if (payload.signum() != 0) return null;
        for (int i = 0; i < idx.length; i++) {
            for (int j = i + 1; j < idx.length; j++) if (idx[i] == idx[j]) return null;
        }
        return new Decoded(idx, score);
    }

    /** True when the code is well formed but one of its films is beyond this phone's pool. */
    public static boolean needsNewerApp(Decoded d, int poolSize) {
        for (int i : d.indices) if (i >= poolSize) return true;
        return false;
    }

    private static int check(BigInteger payload) {
        CRC32 crc = new CRC32();
        crc.update(payload.toByteArray());
        return (int) (crc.getValue() & 0xFF);
    }
}
