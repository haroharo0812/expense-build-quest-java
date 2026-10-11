package buildquest;

import buildquest.core.pixel.Palette;
import buildquest.core.pixel.SpriteBank;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * EXE のアイコン (.ico) を、ドット絵の「瓶」(JAR) から作る。
 * ICO の中身は大きさ違いの PNG (Windows Vista 以降が読める形)。
 */
public final class IconMaker {
    private IconMaker() { }

    public static BufferedImage render(int size) {
        var img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        var s = SpriteBank.get("jar");
        int scale = Math.max(1, size / 12);
        int ox = (size - s.width * scale) / 2, oy = (size - s.height * scale) / 2;
        for (int y = 0; y < s.height; y++)
            for (int x = 0; x < s.width; x++) {
                int p = s.at(x, y);
                if (p < 0) continue;
                for (int dy = 0; dy < scale; dy++)
                    for (int dx = 0; dx < scale; dx++)
                        img.setRGB(ox + x * scale + dx, oy + y * scale + dy, 0xFF000000 | Palette.RGB[p]);
            }
        return img;
    }

    public static void write(Path file) throws IOException {
        int[] sizes = {16, 24, 32, 48, 64, 256};
        List<byte[]> pngs = new ArrayList<>();
        for (int sz : sizes) {
            var out = new ByteArrayOutputStream();
            ImageIO.write(render(sz), "png", out);
            pngs.add(out.toByteArray());
        }
        int headerSize = 6 + 16 * sizes.length;
        int total = headerSize + pngs.stream().mapToInt(b -> b.length).sum();
        var buf = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        int offset = headerSize;
        for (int i = 0; i < sizes.length; i++) {
            int sz = sizes[i];
            buf.put((byte) (sz >= 256 ? 0 : sz)).put((byte) (sz >= 256 ? 0 : sz)).put((byte) 0).put((byte) 0);
            buf.putShort((short) 1).putShort((short) 32).putInt(pngs.get(i).length).putInt(offset);
            offset += pngs.get(i).length;
        }
        for (var p : pngs) buf.put(p);
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, buf.array());
    }
}
