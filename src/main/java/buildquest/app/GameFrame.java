package buildquest.app;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.app.scenes.TitleScene;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * ゲームの窓。384×216 のキャンバスを整数倍に拡大して描き、残りは黒帯にする。
 * 約 60 fps でゲームを進めて再描画する (Swing のタイマーなので、すべて EDT の上で動く)。
 */
public final class GameFrame extends JFrame {
    private final Game game;
    private final PixelCanvas canvas = new PixelCanvas();
    private final Panel panel = new Panel();
    private long last = System.nanoTime();
    private boolean help;
    private Rectangle restoreBounds;
    /** 全画面の切替で dispose したときの「閉じた」通知は無視する。 */
    private int togglingCloses;

    public GameFrame(Game game) {
        super("ビルドクエスト ～ソースコードが動くまで～ (Java版)");
        this.game = game;
        game.exitRequested = this::dispatchClose;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImages(icons());
        panel.setPreferredSize(new Dimension(PixelCanvas.W * 3, PixelCanvas.H * 3));
        panel.setBackground(Color.BLACK);
        panel.setFocusable(true);
        panel.setFocusTraversalKeysEnabled(false);   // Tab もゲームに渡す
        add(panel);
        pack();
        setMinimumSize(new Dimension(PixelCanvas.W + 16, PixelCanvas.H + 39));
        setLocationRelativeTo(null);

        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e);
            }
        });
        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                handleMouse(e);
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (togglingCloses > 0) {
                    togglingCloses--;
                    return;
                }
                game.current.leave();
                game.save();
                game.close();
                System.exit(0);
            }

            @Override
            public void windowOpened(WindowEvent e) {
                panel.requestFocusInWindow();
            }
        });
        new Timer(15, e -> tick()).start();
    }

    private void dispatchClose() {
        dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING));
    }

    /** ウィンドウのアイコン (ドット絵の「瓶」を大きさ違いで)。 */
    static List<Image> icons() {
        var list = new ArrayList<Image>();
        for (int size : new int[] {16, 32, 48, 64}) list.add(buildquest.IconMaker.render(size));
        return list;
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (!help) game.update(dt);
        panel.repaint();
    }

    /** キャンバスを窓に収める位置 (整数倍・中央寄せ)。 */
    private Rectangle viewport() {
        int w = panel.getWidth(), h = panel.getHeight();
        int scale = Math.max(1, Math.min(w / PixelCanvas.W, h / PixelCanvas.H));
        int vw = PixelCanvas.W * scale, vh = PixelCanvas.H * scale;
        return new Rectangle((w - vw) / 2, (h - vh) / 2, vw, vh);
    }

    private final class Panel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            game.draw(canvas);
            if (help) Ui.help(canvas);
            var g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            var vp = viewport();
            g2.drawImage(canvas.buffer, vp.x, vp.y, vp.width, vp.height, null);
        }
    }

    private void handleKey(KeyEvent e) {
        int code = e.getKeyCode();
        if (e.isControlDown() || e.isAltDown()) return;
        switch (code) {
            case KeyEvent.VK_F1 -> {
                help = !help;
                return;
            }
            case KeyEvent.VK_F11 -> {
                toggleFullScreen();
                return;
            }
            case KeyEvent.VK_F12 -> {
                saveScreenshot();
                return;
            }
            case KeyEvent.VK_M -> {
                game.toggleMute();
                return;
            }
            case KeyEvent.VK_PLUS, KeyEvent.VK_ADD, KeyEvent.VK_SEMICOLON -> {
                game.progress.textSpeed = Math.min(120, game.progress.textSpeed + 10);
                game.save();
                return;
            }
            case KeyEvent.VK_MINUS, KeyEvent.VK_SUBTRACT -> {
                game.progress.textSpeed = Math.max(10, game.progress.textSpeed - 10);
                game.save();
                return;
            }
            default -> { }
        }
        if (help) {
            if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_ENTER) help = false;
            return;
        }
        if (game.fading()) return;
        if (code == KeyEvent.VK_ESCAPE && isUndecorated() && game.current instanceof TitleScene) {
            toggleFullScreen();
            return;
        }
        game.current.key(code);
    }

    private void handleMouse(MouseEvent e) {
        panel.requestFocusInWindow();
        if (help) {
            help = false;
            return;
        }
        if (game.fading()) return;
        var vp = viewport();
        if (!vp.contains(e.getPoint())) return;
        int x = (e.getX() - vp.x) * PixelCanvas.W / vp.width;
        int y = (e.getY() - vp.y) * PixelCanvas.H / vp.height;
        game.current.click(x, y, e.getButton() == MouseEvent.BUTTON3 ? 3 : 1);
    }

    private void toggleFullScreen() {
        togglingCloses++;
        dispose();
        if (isUndecorated()) {
            setUndecorated(false);
            setExtendedState(NORMAL);
            if (restoreBounds != null) setBounds(restoreBounds);
        } else {
            restoreBounds = getBounds();
            setUndecorated(true);
            setExtendedState(MAXIMIZED_BOTH);
        }
        setVisible(true);
        panel.requestFocusInWindow();
    }

    /** 今の画面を 3 倍に拡大して「ピクチャ\BuildQuestJava」へ保存する。 */
    private void saveScreenshot() {
        try {
            var dir = Path.of(System.getProperty("user.home"), "Pictures", "BuildQuestJava");
            Files.createDirectories(dir);
            var file = dir.resolve("buildquest_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".png");
            ImageIO.write(Shots.scaled(canvas.buffer, 3), "png", file.toFile());
            game.sfx.play(Sound.CONFIRM);
        } catch (Exception ex) {
            game.sfx.play(Sound.WRONG);
        }
    }
}
