package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.sim.BusinessSim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 8: お金になる (消費税・仕訳・BigDecimal・振込)。 */
final class Art8 {
    private Art8() { }

    static void register(Map<String, Painter> m) {
        m.put("s8_tax", Art8::tax);
        m.put("s8_journal", Art8::journal);
        m.put("s8_bigdecimal", Art8::bigdecimal);
        m.put("s8_balance", Art8::balance);
        m.put("s8_zengin", Art8::zengin);
        m.put("s8_bank", Art8::bank);
        m.put("s8_recap", Art8::recap);
    }

    static String yen(BigDecimal v) {
        return ProjectFacts.n0(v.longValue());
    }

    static void tax(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.text("税額 = 税込額 × 10 ÷ 110  (明細ごとに切捨て)", 10, 20, Yellow);
        var sum = BigDecimal.ZERO;
        for (int i = 0; i < BusinessSim.DEMO_EXPENSE.size(); i++) {
            var e = BusinessSim.DEMO_EXPENSE.get(i);
            int y = 44 + i * 34;
            var raw = e.amount().multiply(BigDecimal.TEN).divide(new BigDecimal("110"), 2, RoundingMode.DOWN);
            var tax = BusinessSim.taxIncluded(e.amount(), BusinessSim.RATE10);
            sum = sum.add(tax);
            if (p(t, 0.3 + i * 1.2, 0.3) <= 0) continue;
            c.text(e.memo(), 10, y, Silver, FontSize.SMALL);
            boolean exact = raw.compareTo(tax) == 0;
            c.text(yen(e.amount()) + " × 10 ÷ 110 = " + String.format("%,.2f", raw) + (exact ? "" : "…"), 20, y + 12, White);
            if (t > 0.9 + i * 1.2) {
                c.arrow(254, y + 18, 270, y + 18, Yellow);
                c.label(yen(tax) + " 円", 276, y + 12, Black, exact ? Green : Orange, FontSize.NORMAL);
                if (!exact) c.text("切捨て", 340, y + 14, Orange, FontSize.SMALL);
            }
        }
        if (t > 3.0) {
            c.fill(10, 114, 364, 1, Silver);
            c.text("消費税の合計 " + yen(sum) + " 円  →  仮払消費税等", 10, 118, Yellow);
            c.text("TaxCalculator: Dec.floor(税込額 × 税率 ÷ (1 + 税率))", 10, 133, Silver, FontSize.SMALL);
        }
    }

    static void journalTable(PixelCanvas c, int x0, int y0, double t, double perLine) {
        var lines = BusinessSim.reimburseJournal(BusinessSim.DEMO_EXPENSE);
        c.fill(x0, y0, 364, 12, Slate);
        c.textCenter("借方", x0 + 91, y0 + 1, White, FontSize.SMALL);
        c.textCenter("貸方", x0 + 273, y0 + 1, White, FontSize.SMALL);
        c.fill(x0 + 182, y0, 1, 80, Silver);
        int dr = 0, cr = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (t < 0.3 + i * perLine) break;
            var l = lines.get(i);
            boolean debit = l.side().equals("借方");
            int row = debit ? dr++ : cr++;
            int bx = debit ? x0 + 4 : x0 + 186;
            int y = y0 + 16 + row * 13;
            c.text(l.account(), bx, y, White, FontSize.SMALL);
            var amt = yen(l.amount());
            c.text(amt, bx + 174 - PixelCanvas.measure(amt, FontSize.SMALL), y, Yellow, FontSize.SMALL);
        }
    }

    static void journal(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        c.text("仕訳 (立替精算・税抜経理)  ExpenseJournalService", 10, 18, Yellow);
        journalTable(c, 10, 36, t, 0.5);
        var lines = BusinessSim.reimburseJournal(BusinessSim.DEMO_EXPENSE);
        if (t > 0.3 + lines.size() * 0.5) {
            c.fill(10, 118, 364, 1, Silver);
            c.text("合計 " + yen(BusinessSim.sum(lines, "借方")), 14, 122, Green);
            c.text("合計 " + yen(BusinessSim.sum(lines, "貸方")), 196, 122, Green);
            check(c, 360, 124, Green);
        }
    }

    static void bigdecimal(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.window(6, 20, 182, 92, Black, Red);
        c.text("double", 14, 26, Red);
        c.text("double d = 0;", 14, 44, White, FontSize.SMALL);
        c.text("for 3 回: d += 0.1;", 14, 56, White, FontSize.SMALL);
        if (t > 0.8) {
            c.text("→ " + BusinessSim.doubleSum(), 14, 74, Red);
            c.text("(2 進数なので 0.1 が割り切れない)", 14, 92, Silver, FontSize.SMALL);
        }
        c.window(196, 20, 182, 92, Black, Green);
        c.text("BigDecimal", 204, 26, Green);
        c.text("d = d.add(new BigDecimal(\"0.1\"));", 204, 44, White, FontSize.SMALL);
        c.text("(これを 3 回)", 204, 56, White, FontSize.SMALL);
        if (t > 1.6) {
            c.text("→ " + BusinessSim.decimalSum().toPlainString(), 204, 74, Green);
            c.text("(10 進数のまま計算する)", 204, 92, Silver, FontSize.SMALL);
        }
        if (t > 2.4) {
            var a = new BigDecimal("2.0");
            var b = new BigDecimal("2.00");
            c.text("2.0 と 2.00:  equals → " + a.equals(b) + "   compareTo → " + a.compareTo(b) + " (等しい)", 8, 118, Yellow, FontSize.SMALL);
            c.text("桁数まで比べる equals ではなく compareTo を使う (題材の決まり)", 8, 131, Silver, FontSize.SMALL);
        }
    }

    static void balance(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var lines = BusinessSim.reimburseJournal(BusinessSim.DEMO_EXPENSE);
        var drFull = BusinessSim.sum(lines, "借方");
        var cr = BusinessSim.sum(lines, "貸方");
        var tax = lines.stream().filter(l -> l.account().contains("消費税")).map(BusinessSim.JournalLine::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        double addTax = p(t, 1.8, 0.6);
        var dr = drFull.subtract(tax).add(tax.multiply(BigDecimal.valueOf(addTax)).setScale(0, RoundingMode.FLOOR));
        double diff = cr.subtract(dr).doubleValue() / 10_000.0;
        int tilt = (int) Math.round(Math.max(-14, Math.min(14, diff * 6)));
        int cx = 192;
        c.fill(cx - 2, 60, 5, 64, Brown);
        c.fill(cx - 24, 122, 50, 6, Brown);
        c.line(cx - 90, 60 - tilt, cx + 90, 60 + tilt, Yellow);
        c.line(cx - 90, 61 - tilt, cx + 90, 61 + tilt, Yellow);
        c.circle(cx, 60, 3, Orange, true);
        pan(c, cx - 90, 60 - tilt, "借方", dr);
        pan(c, cx + 90, 60 + tilt, "貸方", cr);
        if (addTax <= 0) c.label("差額 " + yen(cr.subtract(dr)) + " 円 → 登録できない", 116, 20, White, Red);
        else if (addTax < 1) c.label("仮払消費税等 を借方へ", 130, 20, Black, Yellow);
        else c.label("釣り合った → 登録 OK", 130, 20, Black, Green);
        c.text("JournalService: dr.compareTo(cr) != 0 なら止める", 8, 134, Silver, FontSize.SMALL);
    }

    private static void pan(PixelCanvas c, int x, int y, String side, BigDecimal amount) {
        c.line(x - 20, y + 30, x, y, Silver);
        c.line(x + 20, y + 30, x, y, Silver);
        c.fill(x - 26, y + 30, 52, 5, Silver);
        c.sprite("coin", x - 10, y + 22, 1);
        c.sprite("coin", x + 2, y + 22, 1);
        c.textCenter(side, x, y + 38, White, FontSize.SMALL);
        c.textCenter(yen(amount), x, y + 50, Yellow, FontSize.SMALL);
    }

    static void zengin(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var recs = BusinessSim.zenginSample(1, BusinessSim.demoTotal());
        String[] kinds = {"ヘッダー", "データ", "トレーラー", "エンド"};
        int[] colors = {Sky, Green, Orange, Lavender};
        final int view = 64;
        int maxOff = 120 - view;
        double tri = (t * 10) % (maxOff * 2);
        int off = (int) (tri < maxOff ? tri : maxOff * 2 - tri);
        int bytes = recs.get(1).getBytes(BusinessSim.shiftJis()).length;
        c.text("総合振込ファイル (1 行 " + bytes + " バイト × 4 種類 / windows-31j)", 8, 18, Yellow, FontSize.SMALL);
        final int x0 = 58;
        for (int i = 0; i < view; i++) {
            int col = off + i + 1;
            int px = x0 + i * 5;
            c.fill(px + 2, 40, 1, col % 10 == 0 ? 4 : 2, Silver);
            if (col % 10 == 0) c.text(Integer.toString(col), px - 4, 31, Silver, FontSize.SMALL);
        }
        for (int r = 0; r < recs.size(); r++) {
            int y = 48 + r * 16;
            c.label(kinds[r], 6, y, Black, colors[r]);
            c.fill(x0 - 2, y - 2, view * 5 + 4, 13, Black);
            for (int i = 0; i < view; i++) {
                int ci = off + i;
                char ch = recs.get(r).charAt(ci);
                if (r == 1) {
                    var field = BusinessSim.zenginFieldAt(ci);
                    if (field.equals("振込金額")) c.fill(x0 + i * 5, y - 1, 5, 11, Plum);
                    else if (field.equals("受取人名")) c.fill(x0 + i * 5, y - 1, 5, 11, Forest);
                }
                if (ch != ' ') c.text(String.valueOf(ch), x0 + i * 5, y, ci == 0 ? colors[r] : White, FontSize.SMALL);
            }
        }
        c.fill(x0 - 2, 112, 8, 8, Forest);
        c.text("受取人名", x0 + 8, 112, Silver, FontSize.SMALL);
        c.fill(x0 + 60, 112, 8, 8, Plum);
        c.text("振込金額", x0 + 70, 112, Silver, FontSize.SMALL);
        c.text((off + 1) + "〜" + (off + view) + " 桁目を表示 (左右に流れる)", 190, 112, Silver, FontSize.SMALL);
        c.text("1 桁目 = データ区分 (1/2/8/9)   銀行・口座・受取人は架空", 8, 128, Silver, FontSize.SMALL);
    }

    static void bank(PixelCanvas c, double t, Ctx x) {
        Art1.townBg(c, t);
        c.sprite("pc", 20, 80, 2);
        c.sprite("bank", 160, 60, 4);
        c.labelCenter("銀行", 192, 46, Black, Yellow);
        hero(c, 320, 96, t, false, false);
        c.labelCenter("山田さん", 330, 128, Black, White);
        double k = loop(t, 5);
        if (k < 1.6) fileIcon(c, lerp(52, 156, p(k, 0, 1.6)), 82 - (int) (Math.sin(p(k, 0, 1.6) * Math.PI) * 20), "", White);
        else if (k < 3.6)
            for (int i = 0; i < 4; i++) {
                double pp = p(k, 1.6 + i * 0.2, 1.2);
                if (pp > 0 && pp < 1) c.sprite("coin", lerp(226, 318, pp), 90 - (int) (Math.sin(pp * Math.PI) * 24), 1);
            }
        else c.label("+" + yen(BusinessSim.demoTotal()) + " 円 振込", 290, 70, Black, Green);
    }

    static void recap(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        for (int i = 0; i < 40; i++) c.pixel((i * 97) % 384, TOP + (i * 53) % 60, (i + (int) (t * 4)) % 5 == 0 ? Yellow : Silver);
        for (int f = 0; f < 3; f++) {
            double k = loop(t + f * 0.9, 2.7) / 2.7;
            int fx = 70 + f * 120, fy = 40;
            int r = (int) (k * 22);
            if (k < 0.8)
                for (int a = 0; a < 12; a++) {
                    double ang = a * Math.PI / 6;
                    c.fill(fx + (int) (Math.cos(ang) * r), fy + (int) (Math.sin(ang) * r), 2, 2, new int[] {Pink, Yellow, Sky}[f]);
                }
        }
        String[][] steps = {{"file", "ソース", null}, {"gear", "ビルド", "56"}, {"jar", "JAR", null}, {"app", "起動", null},
            {"lock", "ログイン", null}, {"person", "承認", null}, {"coin", "仕訳", null}, {"bank", "支払", null}};
        int y = 88;
        c.fill(10, y + 22, 364, 3, Peach);
        for (int i = 0; i < steps.length; i++) {
            int sx = 16 + i * 46;
            var size = PixelCanvas.spriteSize(steps[i][0]);
            boolean lit = t > i * 0.4;
            c.sprite(steps[i][0], sx + (16 - size[0]) / 2, y + 18 - size[1], 1, false, lit ? steps[i][2] : "05152535455565768595a5b5c5d5e5f5");
            c.textCenter(steps[i][1], sx + 8, y + 28, lit ? White : Slate, FontSize.SMALL);
        }
        int hx = lerp(4, 16 + 7 * 46, ease(p(t, 0, 3.2)));
        hero(c, hx, y - 34, t, t < 3.2, false);
        if (t > 3.4) c.labelCenter("全行程クリア!", 192, 22, Black, Yellow, FontSize.NORMAL);
    }
}
