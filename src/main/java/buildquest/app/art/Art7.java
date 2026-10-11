package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.sim.BusinessSim;

import java.math.BigDecimal;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 7: 申請の旅 (入力検査・承認ルート・トランザクション・パラメーター化)。 */
public final class Art7 {
    private Art7() { }

    /** ExpenseService.submit の UPDATE 文 (本物の SQL)。 */
    public static final String SUBMIT_SQL = "UPDATE dbo.t_expense_request SET Status = @Status, CurrentStepNo = @Step, "
            + "SubmittedAt = SYSDATETIME(), CompletedAt = NULL, UpdatedAt = SYSDATETIME(), UpdatedByUserId = @User WHERE RequestId = @Id;";

    static void register(Map<String, Painter> m) {
        m.put("s7_form", Art7::form);
        m.put("s7_validate", Art7::validate);
        m.put("s7_route", Art7::route);
        m.put("s7_slider", Art7::slider);
        m.put("s7_tx", Art7::tx);
        m.put("s7_sql", Art7::sql);
        m.put("s7_approve", Art7::approve);
    }

    static String yen(BigDecimal v) {
        return ProjectFacts.n0(v.longValue());
    }

    static void form(PixelCanvas c, double t, Ctx x) {
        bg(c, Slate);
        c.appWindow(6, 17, 372, 128, "経費精算 - 新規 (ワークフロー型基幹システム)", Sky, Silver);
        c.text("件名  大阪出張 (10/2〜10/3)", 14, 32, Black, FontSize.SMALL);
        c.fill(12, 46, 360, 12, Navy);
        String[] head = {"明細", "費目", "金額 (税込)", "消費税"};
        int[] hx = {16, 150, 240, 310};
        for (int i = 0; i < head.length; i++) c.text(head[i], hx[i], 47, White, FontSize.SMALL);
        var sum = BigDecimal.ZERO;
        for (int i = 0; i < BusinessSim.DEMO_EXPENSE.size(); i++) {
            if (t < 0.4 + i * 0.8) break;
            var e = BusinessSim.DEMO_EXPENSE.get(i);
            int y = 62 + i * 14;
            c.text(e.memo(), 16, y, Black, FontSize.SMALL);
            c.text(e.account(), 150, y, Black, FontSize.SMALL);
            c.text(yen(e.amount()), 240, y, Black, FontSize.SMALL);
            if (t > 2.4) c.text(yen(BusinessSim.taxIncluded(e.amount(), BusinessSim.RATE10)), 310, y, Brown, FontSize.SMALL);
            sum = sum.add(e.amount());
        }
        c.fill(12, 96, 360, 1, Slate);
        if (t > 2.0) {
            c.text("合計", 180, 102, Black);
            c.text(yen(sum) + " 円", 240, 102, Navy);
            c.label("recalculate() が計算", 252, 120, Black, Yellow);
        }
        c.fill(16, 118, 60, 16, White);
        c.rect(16, 118, 60, 16, Black);
        c.textCenter("提出", 46, 121, Black, FontSize.SMALL);
    }

    static void validate(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.text("validate(req) … エラーが 1 件でもあれば申請できない", 8, 18, Yellow, FontSize.SMALL);
        String[][] checks = {
            {"件名がある", "ok"},
            {"明細が 1 件以上", "ok"},
            {"金額は 1 円以上", "ok"},
            {"発生日が未来日でない", "ok"},
            {"申請期限 (既定 60 日) 以内", "ok"},
            {"領収書が要る額なら領収書あり", "ok"},
            {"登録番号 T1234567890123", "ok"},
            {"登録番号 T12345 (桁が足りない)", "warn"},
        };
        for (int i = 0; i < checks.length; i++) {
            if (t < 0.3 + i * 0.3) break;
            int y = 32 + i * 13;
            boolean ok = checks[i][1].equals("ok");
            if (ok) check(c, 12, y + 1, Green);
            else cross(c, 12, y + 1, 6, Orange);
            c.text(checks[i][0], 26, y, ok ? White : Orange, FontSize.SMALL);
        }
        if (t > 3) {
            c.window(220, 40, 156, 70, Black, Orange);
            c.text("isValidInvoiceRegNo", 228, 46, Yellow, FontSize.SMALL);
            c.text("T1234567890123 → " + BusinessSim.isValidInvoiceRegNo("T1234567890123"), 228, 62, White, FontSize.SMALL);
            c.text("T12345 → " + BusinessSim.isValidInvoiceRegNo("T12345"), 228, 76, White, FontSize.SMALL);
            c.text("(形式違いは警告で知らせる)", 228, 94, Silver, FontSize.SMALL);
        }
    }

    static void rulesTable(PixelCanvas c, int y0, BigDecimal amount, double t) {
        c.fill(6, y0, 372, 11, Slate);
        c.text("ルール名", 10, y0 + 1, White, FontSize.SMALL);
        c.text("金額の範囲", 128, y0 + 1, White, FontSize.SMALL);
        c.text("順", 250, y0 + 1, White, FontSize.SMALL);
        c.text("ステップ (seed の値)", 270, y0 + 1, White, FontSize.SMALL);
        var rules = BusinessSim.EXPENSE_RULES;
        for (int i = 0; i < rules.size(); i++) {
            var r = rules.get(i);
            int y = y0 + 13 + i * 10;
            boolean hit = amount.compareTo(r.min()) >= 0 && amount.compareTo(r.max()) <= 0;
            if (hit && t > 1.2) c.fill(6, y - 1, 372, 10, Forest);
            int col = hit || t < 1.2 ? White : Slate;
            c.text(r.ruleName(), 10, y, col, FontSize.SMALL);
            c.text(yen(r.min()) + "〜" + yen(r.max().setScale(0, java.math.RoundingMode.FLOOR)), 128, y, col, FontSize.SMALL);
            c.text(Integer.toString(r.stepNo()), 252, y, col, FontSize.SMALL);
            c.text(r.stepName(), 270, y, col, FontSize.SMALL);
        }
    }

    static void route(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        c.text("m_approval_rule (RuleGroup = EXPENSE) の行", 8, 17, Yellow, FontSize.SMALL);
        if (t > 1.6) c.label("40,600 円 → 2 段", 284, 17, Black, Green);
        rulesTable(c, 28, new BigDecimal("40600"), t);
        c.fill(0, 132, PixelCanvas.W, 14, Black);
        c.text("… AND @Amount >= MinAmount AND @Amount <= MaxAmount ORDER BY StepNo;", 6, 133, Silver, FontSize.SMALL);
    }

    static void slider(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        double k = loop(t, 8) / 8;
        double tri = k < 0.5 ? k * 2 : 2 - k * 2;
        long amount = Math.round(400_000 * tri / 1000) * 1000;
        var a = BigDecimal.valueOf(amount);
        c.text("金額", 10, 22, White);
        c.fill(50, 28, 300, 4, Slate);
        int knob = 50 + (int) (300 * amount / 400_000.0);
        c.fill(knob - 3, 22, 7, 16, Yellow);
        for (long mark : new long[] {50_000, 300_000}) {
            int mx = 50 + (int) (300 * mark / 400_000.0);
            c.fill(mx, 34, 1, 6, Orange);
            c.text(ProjectFacts.n0(mark), mx - 18, 42, Orange, FontSize.SMALL);
        }
        c.label(ProjectFacts.n0(amount) + " 円", knob - 20, 54, Black, Yellow, FontSize.NORMAL);
        var steps = BusinessSim.route(a);
        for (int i = 0; i < steps.size(); i++) {
            int bx = 14 + i * 92;
            block(c, bx, 84, 80, 22, steps.get(i).stepName(), steps.get(i).stepName().contains("役員") ? Pink
                    : steps.get(i).stepName().contains("経理部長") ? Orange : Green, Black, FontSize.NORMAL);
            if (i < steps.size() - 1) c.arrow(bx + 80, 95, bx + 92, 95, White);
        }
        c.text(steps.isEmpty() ? "" : steps.get(0).ruleName(), 14, 112, Silver, FontSize.SMALL);
        c.text("プログラムを変えず、マスタの行を変えればルールが変わる", 14, 128, Silver, FontSize.SMALL);
    }

    static void tx(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        String[] steps = {"DELETE t_approval_task (前のルート)", "INSERT t_approval_task × 2", "UPDATE t_expense_request (承認待ち)",
            "INSERT 履歴 (addHistory)", "INSERT 監査ログ (AuditService.log)"};
        double k = loop(t, 10);
        boolean failRun = k >= 5;
        double kk = failRun ? k - 5 : k;
        c.window(6, 18, 250, 104, Black, failRun ? Red : Green);
        c.text("db.inTransaction(tx -> { … })", 14, 24, Yellow, FontSize.SMALL);
        int done = (int) (kk / 0.6);
        for (int i = 0; i < steps.length; i++) {
            int y = 40 + i * 13;
            boolean reached = i < done;
            if (failRun && i == 3 && done > 3) {
                cross(c, 14, y + 1, 6, Red);
                c.text("例外が出た!", 26, y, Red, FontSize.SMALL);
                continue;
            }
            if (failRun && i > 3) continue;
            if (reached) check(c, 14, y + 1, Green);
            c.text(steps[i], 26, y, reached ? White : Slate, FontSize.SMALL);
        }
        c.sprite("db", 286, 40, 3);
        if (!failRun && done >= steps.length) {
            c.label("commit → 全部確定", 262, 96, Black, Green);
        } else if (failRun && done > 3) {
            c.label("rollback → 全部取消", 262, 96, Black, Red);
            for (int i = 0; i < 3; i++) c.line(26, 44 + i * 13, 220, 44 + i * 13, Red);
        }
        c.text("con.setAutoCommit(false) で始め、最後に commit / 失敗なら rollback", 6, 128, Silver, FontSize.SMALL);
    }

    static void sql(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        c.text("書いた SQL (C# 版と同じ @名前)", 8, 17, Yellow, FontSize.SMALL);
        var lines = PixelCanvas.wrap(SUBMIT_SQL, 366, FontSize.SMALL);
        for (int i = 0; i < lines.size() && i < 3; i++) c.text(lines.get(i), 10, 29 + i * 10, White, FontSize.SMALL);
        if (t > 1.0) {
            c.text("Database.rewrite が、渡された @名前 を ? に置き換える", 8, 70, Silver, FontSize.SMALL);
            var rewritten = SUBMIT_SQL.replace("@Status", "?").replace("@Step", "?").replace("@User", "?").replace("@Id", "?");
            var rl = PixelCanvas.wrap(rewritten, 366, FontSize.SMALL);
            for (int i = 0; i < rl.size() && i < 3; i++) c.text(rl.get(i), 10, 80 + i * 9, Green, FontSize.SMALL);
        }
        if (t > 2.0) {
            c.window(6, 108, 372, 38, Black, Orange);
            c.text("PreparedStatement に順に渡す値", 14, 112, Orange, FontSize.SMALL);
            c.text("1: \"PENDING\"   2: 1   3: (申請者の UserId)   4: (申請の RequestId)", 14, 122, White, FontSize.SMALL);
            c.text("値は SQL の文章にはならないので、' や -- を含んでも命令にならない", 14, 132, Silver, FontSize.SMALL);
        }
    }

    static void approve(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        String[] who = {"部門長承認", "経理確認"};
        for (int i = 0; i < who.length; i++) {
            int bx = 40 + i * 130;
            c.sprite("person", bx + 20, 40, 3);
            c.text(who[i], bx, 80, White, FontSize.SMALL);
            if (t > 0.8 + i * 1.2) {
                c.sprite("stamp", bx + 46, 50, 2);
                c.text("承認", bx + 46, 70, Red, FontSize.SMALL);
            }
            if (i < who.length - 1) c.arrow(bx + 70, 56, bx + 120, 56, t > 0.8 + i * 1.2 ? Yellow : Slate);
        }
        if (t > 3.2) {
            c.arrow(300, 56, 318, 56, Yellow);
            block(c, 320, 46, 56, 20, "承認済", Green, Black, FontSize.NORMAL);
            c.text("Status = APPROVED", 270, 96, Green, FontSize.SMALL);
        }
        c.text("次のステップは CurrentStepNo で管理 (WAITING → APPROVED)", 8, 128, Silver, FontSize.SMALL);
    }
}
