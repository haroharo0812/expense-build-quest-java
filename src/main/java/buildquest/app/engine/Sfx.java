package buildquest.app.engine;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.ByteArrayOutputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * 矩形波のピコピコ音をその場で作って鳴らす (音声ファイルは同梱しない)。
 * javax.sound.sampled の Clip に 8 ビット・モノラルの PCM を渡す。
 * 音を出せない PC (音声装置なし・自動撮影) では何もしないで遊べるようにする。
 */
public final class Sfx implements AutoCloseable {
    public enum Sound { BLIP, SELECT, CONFIRM, CORRECT, WRONG, CLEAR }

    public static final int RATE = 22050;
    private final Map<Sound, Clip> clips = new EnumMap<>(Sound.class);
    private volatile boolean available;
    public volatile boolean muted;

    /** 音の設計 (周波数 Hz と秒数の並び)。 */
    public static double[][] notes(Sound s) {
        return switch (s) {
            case BLIP -> new double[][] {{880, 0.03}};
            case SELECT -> new double[][] {{660, 0.04}};
            case CONFIRM -> new double[][] {{784, 0.05}, {1046, 0.07}};
            case CORRECT -> new double[][] {{784, 0.07}, {988, 0.07}, {1318, 0.14}};
            case WRONG -> new double[][] {{196, 0.12}, {147, 0.18}};
            case CLEAR -> new double[][] {{523, 0.1}, {659, 0.1}, {784, 0.1}, {1046, 0.25}};
        };
    }

    /** 8 ビット (符号なし) モノラルの矩形波。少しずつ小さくする。 */
    public static byte[] wave(double[][] notes) {
        var out = new ByteArrayOutputStream();
        for (var n : notes) {
            double hz = n[0], sec = n[1];
            int count = (int) (RATE * sec);
            for (int i = 0; i < count; i++) {
                double phase = (i * hz / RATE) % 1.0;
                double env = 1.0 - (double) i / count * 0.7;
                double v = (phase < 0.5 ? 1 : -1) * 38 * env;
                out.write((int) (128 + v));
            }
        }
        return out.toByteArray();
    }

    public Sfx(boolean enable) {
        if (!enable) return;
        // 音声装置の準備は時間がかかることがあるので、裏で行う
        var t = new Thread(() -> {
            try {
                var fmt = new AudioFormat(RATE, 8, 1, false, false);
                for (var s : Sound.values()) {
                    var data = wave(notes(s));
                    var clip = AudioSystem.getClip();
                    clip.open(fmt, data, 0, data.length);
                    clips.put(s, clip);
                }
                available = true;
            } catch (Throwable ex) {
                available = false;
            }
        }, "sfx-init");
        t.setDaemon(true);
        t.start();
    }

    public boolean available() {
        return available;
    }

    public void play(Sound s) {
        if (muted || !available) return;
        try {
            var c = clips.get(s);
            if (c == null) return;
            c.stop();
            c.setFramePosition(0);
            c.start();
        } catch (Throwable ex) {
            // 音が出せなくても遊べるようにする
        }
    }

    @Override
    public void close() {
        for (var c : clips.values()) {
            try {
                c.close();
            } catch (Throwable ex) {
                // 閉じられなくてもよい
            }
        }
    }
}
