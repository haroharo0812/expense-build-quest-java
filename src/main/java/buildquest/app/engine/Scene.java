package buildquest.app.engine;

/** 画面 1 枚分 (タイトル・マップ・ステージ・クイズ…)。 */
public abstract class Scene {
    /** マウスのボタン (java.awt.event.MouseEvent の BUTTON1 / BUTTON3 と同じ番号)。 */
    public static final int LEFT = 1;
    public static final int RIGHT = 3;

    protected final Game game;

    /** この画面に来てからの経過秒。 */
    public double time;

    protected Scene(Game game) {
        this.game = game;
    }

    public void update(double dt) {
        time += dt;
    }

    public abstract void draw(PixelCanvas c);

    /** キー (java.awt.event.KeyEvent の VK_ 番号)。 */
    public void key(int code) {
    }

    /** クリック位置はキャンバス座標 (384×216)。 */
    public void click(int x, int y, int button) {
    }

    public void leave() {
    }
}
