package buildquest.core.pixel;

import java.util.List;

/** ドット絵 1 枚。pixels はパレット番号 (-1 = 透明)。 */
public final class Sprite {
    public final String name;
    public final int width;
    public final int height;
    public final int[] pixels;

    public Sprite(String name, List<String> rows) {
        if (rows.isEmpty()) throw new IllegalArgumentException("空のドット絵です。");
        int w = rows.get(0).length();
        for (var r : rows)
            if (r.length() != w) throw new IllegalArgumentException(name + ": 行の長さがそろっていません。");
        this.name = name;
        this.width = w;
        this.height = rows.size();
        this.pixels = new int[w * rows.size()];
        for (int y = 0; y < rows.size(); y++)
            for (int x = 0; x < w; x++)
                pixels[y * w + x] = Palette.indexOf(rows.get(y).charAt(x));
    }

    public int at(int x, int y) {
        return pixels[y * width + x];
    }
}
