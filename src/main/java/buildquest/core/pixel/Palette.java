package buildquest.core.pixel;

/** 16 色パレット (PICO-8 と同じ並び)。番号 0〜15 を 16 進 1 文字で書く。 */
public final class Palette {
    private Palette() { }

    public static final int Black = 0, Navy = 1, Plum = 2, Forest = 3, Brown = 4, Slate = 5, Silver = 6, White = 7,
            Red = 8, Orange = 9, Yellow = 10, Green = 11, Sky = 12, Lavender = 13, Pink = 14, Peach = 15;

    /** RGB (アルファなし)。 */
    public static final int[] RGB = {
        0x000000, 0x1D2B53, 0x7E2553, 0x008751,
        0xAB5236, 0x5F574F, 0xC2C3C7, 0xFFF1E8,
        0xFF004D, 0xFFA300, 0xFFEC27, 0x00E436,
        0x29ADFF, 0x83769C, 0xFF77A8, 0xFFCCAA,
    };

    /** '.' と ' ' は透明 (-1)。 */
    public static int indexOf(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    }
}
