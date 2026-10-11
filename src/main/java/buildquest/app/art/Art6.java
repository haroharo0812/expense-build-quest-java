package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.sim.BusinessSim;

import java.util.Arrays;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 6: 門番の試練 (パスワード認証)。 */
final class Art6 {
    private Art6() { }

    static void register(Map<String, Painter> m) {
        m.put("s6_form", Art6::form);
        m.put("s6_fetch", Art6::fetch);
        m.put("s6_pbkdf2", Art6::pbkdf2);
        m.put("s6_compare", Art6::compare);
        m.put("s6_lock", Art6::lock);
    }

    static void loginForm(PixelCanvas c, int x0, int y0, double t, boolean pressed) {
        c.appWindow(x0, y0, 180, 104, "ログイン - ワークフロー型基幹システム", Sky, Silver);
        c.text("ログインID", x0 + 10, y0 + 22, Black, FontSize.SMALL);
        c.fill(x0 + 70, y0 + 20, 100, 13, White);
        c.rect(x0 + 70, y0 + 20, 100, 13, Slate);
        var id = "yamada";
        c.text(id.substring(0, (int) (id.length() * p(t, 0.2, 0.8))), x0 + 73, y0 + 22, Black, FontSize.SMALL);
        c.text("パスワード", x0 + 10, y0 + 44, Black, FontSize.SMALL);
        c.fill(x0 + 70, y0 + 42, 100, 13, White);
        c.rect(x0 + 70, y0 + 42, 100, 13, Slate);
        int n = (int) (10 * p(t, 1.1, 1.0));
        for (int i = 0; i < n; i++) c.circle(x0 + 76 + i * 8, y0 + 48, 2, Black, true);
        int bx = x0 + 60, by = y0 + 70, d = pressed ? 1 : 0;
        c.fill(bx + d, by + d, 60, 16, pressed ? Slate : White);
        c.rect(bx, by, 60, 16, Black);
        c.textCenter("ログイン", bx + 30 + d, by + 3 + d, Black, FontSize.SMALL);
    }

    static void form(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        boolean pressed = t > 2.4 && t < 2.7;
        loginForm(c, 10, 22, t, pressed);
        if (t > 2.4) cursor(c, 104, 102);
        if (t > 2.7) {
            int off = (int) (t * 10);
            c.arrow(194, 100, 236, 100, Yellow, 2, -off);
            c.label("ボタンの処理 (EDT)", 230, 74, Black, Yellow);
            block(c, 240, 88, 136, 24, "AuthService.login(id, pw)", Green, Black);
            c.text("パスワード欄は JPasswordField", 196, 120, Silver, FontSize.SMALL);
            c.text("(getPassword で char[] を取り出す)", 196, 131, Silver, FontSize.SMALL);
        }
    }

    static void fetch(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.sprite("db", 14, 40, 3);
        c.labelCenter("m_user", 35, 30, Black, Orange);
        double pp = ease(p(t, 0.3, 0.8));
        int wx = lerp(40, 70, pp);
        c.window(wx, 34, 300, 82, Black, Orange);
        if (pp >= 1) {
            c.text("LoginId", wx + 10, 42, Silver, FontSize.SMALL);
            c.text("yamada", wx + 80, 42, White, FontSize.SMALL);
            c.text("PasswordSalt", wx + 10, 56, Silver, FontSize.SMALL);
            c.text(BusinessSim.hex(x.salt(), 0, 16), wx + 80, 56, Yellow, FontSize.SMALL);
            c.text("PasswordHash", wx + 10, 70, Silver, FontSize.SMALL);
            c.text(BusinessSim.hex(x.key(), 0, 16), wx + 80, 70, Green, FontSize.SMALL);
            c.text(BusinessSim.hex(x.key(), 16, 16), wx + 80, 80, Green, FontSize.SMALL);
            c.text("FailedLoginCount", wx + 10, 94, Silver, FontSize.SMALL);
            c.text("0", wx + 100, 94, White, FontSize.SMALL);
        }
        if (t > 1.4) {
            c.text("パスワード", 120, 124, Silver);
            c.line(116, 130, 186, 130, Red);
            c.line(116, 131, 186, 131, Red);
            c.text("は保存しない", 190, 124, Red);
        }
    }

    static void pbkdf2(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.label("パスワード ●●●●●●●●●●", 10, 24, Black, White);
        c.label("ソルト " + BusinessSim.hex(x.salt(), 0, 4) + " …", 10, 40, Black, Yellow);
        int off = (int) (t * 10);
        c.arrow(130, 30, 150, 60, White, 2, -off);
        c.arrow(110, 46, 150, 64, White, 2, -off);
        c.fill(152, 50, 80, 50, Slate);
        c.rect(152, 50, 80, 50, Black);
        c.textCenter("HMAC-SHA256", 192, 54, White, FontSize.SMALL);
        gear(c, 166, 70, t * 3, 2, "56");
        gear(c, 196, 72, t * 3 + 0.1, 2, "59");
        double pp = p(t, 0.2, 2.6);
        long count = (long) (BusinessSim.ITERATIONS * Math.pow(pp, 1.6));
        c.fill(152, 104, 80, 14, Black);
        c.textCenter(String.format("%,d 回", count), 192, 106, Yellow);
        c.bar(152, 120, 80, 3, pp, Yellow, Slate);
        c.text("MessageDigest で", 10, 70, Silver, FontSize.SMALL);
        c.text("HMAC を自前で組む", 10, 81, Silver, FontSize.SMALL);
        c.text("(JCE の PBKDF2 は空の", 10, 96, Slate, FontSize.SMALL);
        c.text(" パスワードを拒む実装がある)", 10, 107, Slate, FontSize.SMALL);
        if (pp >= 1) {
            c.arrow(234, 76, 250, 76, Green);
            c.window(252, 50, 126, 54, Black, Green);
            c.text("できた鍵 (32B)", 258, 56, Green, FontSize.SMALL);
            for (int r = 0; r < 4; r++) c.text(BusinessSim.hex(x.key(), r * 8, 8), 258, 68 + r * 9, White, FontSize.SMALL);
            c.label("このPCで " + x.measured().getOrDefault("pbkdf2ms", "?") + " ミリ秒", 254, 112, Black, Yellow);
        }
    }

    static void compare(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var wrong = x.key().clone();
        wrong[0] ^= 0x5A;
        wrong[7] ^= 0x11;
        int cursor = (int) (loop(t, 5.5) / 0.1);
        row(c, 20, "正しいパスワードで計算", x.key(), x.key(), cursor);
        row(c, 76, "まちがったパスワードで計算", wrong, x.key(), cursor);
        c.text("MessageDigest.isEqual(actual, expectedHash)", 150, 134, Silver, FontSize.SMALL);
    }

    private static void row(PixelCanvas c, int y, String title, byte[] a, byte[] b, int cursor) {
        c.text(title, 10, y, White, FontSize.SMALL);
        int at = Math.min(cursor, 31);
        c.text(String.format("%2d バイト目  %02X と %02X", at + 1, a[at] & 0xFF, b[at] & 0xFF), 200, y, a[at] == b[at] ? Green : Red, FontSize.SMALL);
        for (int i = 0; i < 32; i++) {
            int cx = 10 + i * 11;
            boolean done = i < cursor;
            boolean same = a[i] == b[i];
            c.fill(cx, y + 13, 9, 9, !done ? Slate : same ? Green : Red);
            c.fill(cx, y + 24, 9, 9, !done ? Slate : Sky);
        }
        if (cursor < 32) c.rect(10 + cursor * 11 - 1, y + 12, 11, 22, Yellow);
        else {
            boolean ok = Arrays.equals(a, b);
            c.label(ok ? "全部一致 → ログイン成功" : "不一致 (それでも 32 バイト全部比べた)", 10, y + 38, Black, ok ? Green : Red);
        }
    }

    static void lock(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.text("失敗回数", 10, 22, White, FontSize.SMALL);
        double k = loop(t, 8);
        int max = BusinessSim.MAX_FAILED_ATTEMPTS;
        int fails = Math.min(max, (int) (k / 0.6));
        for (int i = 0; i < max; i++) {
            c.rect(60 + i * 20, 20, 16, 16, Silver);
            if (i < fails) cross(c, 64 + i * 20, 24, 7, Red);
        }
        if (fails >= max) {
            c.sprite("lock", 40, 50, 4);
            long remain = Math.max(0, BusinessSim.LOCK_DURATION.toSeconds() - (long) ((k - 3.0) * 60));
            c.window(90, 54, 120, 36, Black, Red);
            c.text("ロック中", 98, 60, Red, FontSize.SMALL);
            c.text(String.format("あと %02d:%02d", remain / 60, remain % 60), 98, 72, White);
            c.text("(早送り表示)", 98, 94, Slate, FontSize.SMALL);
        }
        c.window(230, 22, 148, 104, Black, Green);
        c.text("成功したら", 238, 30, Green, FontSize.SMALL);
        c.text("FailedLoginCount = 0", 238, 44, White, FontSize.SMALL);
        c.text("LockedUntil = NULL", 238, 56, White, FontSize.SMALL);
        c.sprite("house", 268, 72, 2, false, "8b");
        if (blink(t, 1)) c.fill(282, 92, 6, 8, Yellow);
        c.text("メイン画面へ", 262, 112, Green, FontSize.SMALL);
    }
}
