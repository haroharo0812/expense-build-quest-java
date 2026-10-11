package buildquest.core.sim;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 動いている基幹システムの中で起きることを、画面に出せる大きさで再現する。
 * 値と式は expense-accounting-java の実装 (ApprovalRouteBuilder / TaxCalculator / ExpenseJournalService /
 * JournalService / ZenginWriter / PasswordHasher / AuthService) と db\02_master_seed.sql に合わせてある。
 */
public final class BusinessSim {
    private BusinessSim() { }

    /** 承認ルートマスタ (m_approval_rule) の経費精算 (RuleGroup = EXPENSE) の行。 */
    public record ApprovalRule(String ruleName, BigDecimal min, BigDecimal max, int stepNo, String stepName, String approverType) { }

    private static ApprovalRule rule(String name, String min, String max, int step, String stepName, String type) {
        return new ApprovalRule(name, new BigDecimal(min), new BigDecimal(max), step, stepName, type);
    }

    public static final List<ApprovalRule> EXPENSE_RULES = List.of(
            rule("少額 (5万円未満)", "0", "49999.99", 1, "部門長承認", "DEPT_MANAGER"),
            rule("少額 (5万円未満)", "0", "49999.99", 2, "経理確認", "ROLE"),
            rule("中額 (5万〜30万円未満)", "50000", "299999.99", 1, "部門長承認", "DEPT_MANAGER"),
            rule("中額 (5万〜30万円未満)", "50000", "299999.99", 2, "経理確認", "ROLE"),
            rule("中額 (5万〜30万円未満)", "50000", "299999.99", 3, "役員承認", "ROLE"),
            rule("高額 (30万円以上)", "300000", "999999999.99", 1, "部門長承認", "DEPT_MANAGER"),
            rule("高額 (30万円以上)", "300000", "999999999.99", 2, "経理確認", "ROLE"),
            rule("高額 (30万円以上)", "300000", "999999999.99", 3, "経理部長承認", "USER"),
            rule("高額 (30万円以上)", "300000", "999999999.99", 4, "役員承認", "ROLE"));

    /** ApprovalRouteBuilder と同じ絞り込み: @Amount &gt;= MinAmount AND @Amount &lt;= MaxAmount を StepNo 順に。 */
    public static List<ApprovalRule> route(BigDecimal amount) {
        return EXPENSE_RULES.stream()
                .filter(r -> amount.compareTo(r.min()) >= 0 && amount.compareTo(r.max()) <= 0)
                .sorted((a, b) -> Integer.compare(a.stepNo(), b.stepNo()))
                .toList();
    }

    /*================================================================ 消費税 */

    /** kikan.core.Dec.div と同じく 28 桁で割る。 */
    private static final MathContext DIV = new MathContext(28, RoundingMode.HALF_EVEN);

    /** TaxCalculator と同じ: 税額 = 税込額 × 税率 ÷ (1 + 税率) を明細単位で切捨て (FLOOR)。 */
    public static BigDecimal taxIncluded(BigDecimal amount, BigDecimal rate) {
        var raw = amount.multiply(rate).divide(BigDecimal.ONE.add(rate), DIV);
        var tax = raw.setScale(0, RoundingMode.FLOOR);
        return tax.compareTo(amount) > 0 ? amount : tax;
    }

    public static final BigDecimal RATE10 = new BigDecimal("0.10");

    /** 経費精算の見本 (新幹線とホテル)。 */
    public record ExpenseLine(String memo, String account, BigDecimal amount) { }

    public static final List<ExpenseLine> DEMO_EXPENSE = List.of(
            new ExpenseLine("新幹線 東京⇔大阪", "旅費交通費", new BigDecimal("28600")),
            new ExpenseLine("ホテル 1 泊", "旅費交通費", new BigDecimal("12000")));

    public static BigDecimal demoTotal() {
        return DEMO_EXPENSE.stream().map(ExpenseLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 仕訳の 1 行 (借方 / 貸方)。 */
    public record JournalLine(String side, String account, BigDecimal amount) { }

    /**
     * 立替精算 (REIMBURSE) の仕訳: 借) 費用 + 仮払消費税等 / 貸) 未払金。
     * ExpenseJournalService と同じく、費用は勘定科目ごとにまとめ、仮払消費税等は合計 1 行にする。
     */
    public static List<JournalLine> reimburseJournal(List<ExpenseLine> lines) {
        var result = new ArrayList<JournalLine>();
        var byAccount = new java.util.LinkedHashMap<String, BigDecimal>();
        var taxTotal = BigDecimal.ZERO;
        var total = BigDecimal.ZERO;
        for (var l : lines) {
            var tax = taxIncluded(l.amount(), RATE10);
            byAccount.merge(l.account(), l.amount().subtract(tax), BigDecimal::add);
            taxTotal = taxTotal.add(tax);
            total = total.add(l.amount());
        }
        for (var e : byAccount.entrySet()) result.add(new JournalLine("借方", e.getKey(), e.getValue()));
        if (taxTotal.signum() > 0) result.add(new JournalLine("借方", "仮払消費税等", taxTotal));
        result.add(new JournalLine("貸方", "未払金", total));
        return result;
    }

    public static BigDecimal sum(List<JournalLine> lines, String side) {
        return lines.stream().filter(l -> l.side().equals(side)).map(JournalLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** JournalService と同じ: 借方合計と貸方合計が compareTo で一致するか。 */
    public static boolean isBalanced(List<JournalLine> lines) {
        return sum(lines, "借方").compareTo(sum(lines, "貸方")) == 0;
    }

    /** ExpenseService.isValidInvoiceRegNo と同じ: T (t) + 13 桁の数字。 */
    public static boolean isValidInvoiceRegNo(String no) {
        if (no == null || no.isBlank()) return false;
        var s = no.strip();
        return s.length() == 14 && (s.charAt(0) == 'T' || s.charAt(0) == 't')
                && s.substring(1).chars().allMatch(ch -> ch >= '0' && ch <= '9');
    }

    /*================================================================ ログイン */

    /** AuthService: 5 回失敗で 15 分ロック。 */
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    public static LocalDateTime lockUntil(int failedCount, LocalDateTime now) {
        return failedCount >= MAX_FAILED_ATTEMPTS ? now.plus(LOCK_DURATION) : null;
    }

    /** PasswordHasher と同じ条件 (PBKDF2-HMAC-SHA256 / 16 バイトのソルト / 32 バイト / 10 万回)。 */
    public static final int ITERATIONS = 100_000;
    public static final int SALT_SIZE = 16;
    public static final int KEY_SIZE = 32;

    public static byte[] deriveKey(String password, byte[] salt) {
        return pbkdf2Sha256(password.getBytes(StandardCharsets.UTF_8), salt, ITERATIONS, KEY_SIZE);
    }

    /**
     * PasswordHasher.pbkdf2Sha256 と同じ組み方: HMAC-SHA256 を MessageDigest で直接組む
     * (内側・外側のダイジェストを ipad / opad で用意しておき、clone して使い回す)。
     */
    public static byte[] pbkdf2Sha256(byte[] password, byte[] salt, int iterations, int keyLength) {
        try {
            final int blockSize = 64;
            final int hLen = 32;
            var md = MessageDigest.getInstance("SHA-256");
            var key = password.length > blockSize ? md.digest(password) : password;
            var ipad = new byte[blockSize];
            var opad = new byte[blockSize];
            for (int i = 0; i < blockSize; i++) {
                byte k = i < key.length ? key[i] : 0;
                ipad[i] = (byte) (k ^ 0x36);
                opad[i] = (byte) (k ^ 0x5c);
            }
            var inner = MessageDigest.getInstance("SHA-256");
            inner.update(ipad);
            var outer = MessageDigest.getInstance("SHA-256");
            outer.update(opad);
            var result = new byte[keyLength];
            int blocks = (keyLength + hLen - 1) / hLen;
            int pos = 0;
            for (int block = 1; block <= blocks; block++) {
                var i1 = (MessageDigest) inner.clone();
                i1.update(salt);
                i1.update(new byte[] {(byte) (block >>> 24), (byte) (block >>> 16), (byte) (block >>> 8), (byte) block});
                var o1 = (MessageDigest) outer.clone();
                var u = o1.digest(i1.digest());
                var t = Arrays.copyOf(u, hLen);
                for (int it = 1; it < iterations; it++) {
                    var ii = (MessageDigest) inner.clone();
                    var oo = (MessageDigest) outer.clone();
                    u = oo.digest(ii.digest(u));
                    for (int j = 0; j < hLen; j++) t[j] ^= u[j];
                }
                int n = Math.min(hLen, keyLength - pos);
                System.arraycopy(t, 0, result, pos, n);
                pos += n;
            }
            return result;
        } catch (NoSuchAlgorithmException | CloneNotSupportedException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record Measured(byte[] key, double milliseconds) { }

    /** この PC で 10 万回の PBKDF2 に何ミリ秒かかるかを実測する。 */
    public static Measured measurePbkdf2(String password, byte[] salt) {
        long t0 = System.nanoTime();
        var key = deriveKey(password, salt);
        long t1 = System.nanoTime();
        return new Measured(key, (t1 - t0) / 1_000_000.0);
    }

    public static String hex(byte[] b, int from, int count) {
        var sb = new StringBuilder();
        for (int i = from; i < from + count && i < b.length; i++) sb.append(String.format("%02X", b[i] & 0xFF));
        return sb.toString();
    }

    /*================================================================ 全銀 */

    public static final int ZENGIN_RECORD_LENGTH = 120;

    /** Shift_JIS (C# のコードページ 932 と同じ windows-31j)。ZenginWriter.shiftJis() と同じ。 */
    public static Charset shiftJis() {
        return Charset.forName("windows-31j");
    }

    /** データレコード (2) の項目と桁数。ZenginWriter.buildData と同じ並び (合計 120)。 */
    public record Field(String name, int length) { }

    public static final List<Field> ZENGIN_DATA_FIELDS = List.of(
            new Field("データ区分", 1), new Field("被仕向銀行番号", 4), new Field("被仕向銀行名", 15),
            new Field("被仕向支店番号", 3), new Field("被仕向支店名", 15), new Field("手形交換所番号", 4),
            new Field("預金種目", 1), new Field("口座番号", 7), new Field("受取人名", 30), new Field("振込金額", 10),
            new Field("新規コード", 1), new Field("顧客コード1", 10), new Field("顧客コード2", 10),
            new Field("振込指定区分", 1), new Field("識別表示", 1), new Field("ダミー", 7));

    /** データレコードで、桁 (0 始まり) がどの項目かを返す。 */
    public static String zenginFieldAt(int column) {
        int pos = 0;
        for (var f : ZENGIN_DATA_FIELDS) {
            if (column < pos + f.length()) return f.name();
            pos += f.length();
        }
        return "";
    }

    private static String fit(String s) {
        return s.length() >= ZENGIN_RECORD_LENGTH ? s.substring(0, ZENGIN_RECORD_LENGTH) : s + " ".repeat(ZENGIN_RECORD_LENGTH - s.length());
    }

    private static String num(String v, int len) {
        var s = v.length() > len ? v.substring(v.length() - len) : v;
        return "0".repeat(len - s.length()) + s;
    }

    private static String kana(String v, int len) {
        return v.length() >= len ? v.substring(0, len) : v + " ".repeat(len - v.length());
    }

    /**
     * 全銀協 総合振込の 1 ファイル分 (1=ヘッダー / 2=データ / 8=トレーラー / 9=エンド)。
     * 項目の並びと桁数は ZenginWriter と同じ。銀行名・口座・受取人は架空。カナは半角 (濁点も 1 桁)。
     */
    public static List<String> zenginSample(int count, BigDecimal total) {
        var amount = Long.toString(total.longValue());
        return List.of(
                fit("1" + "21" + "0" + num("123456789", 10) + kana("ｻﾝﾌﾟﾙｸｳﾁﾖｳｾﾂﾋﾞ(ｶ", 40) + "1031"
                        + num("9999", 4) + kana("ｻﾝﾌﾟﾙｷﾞﾝｺｳ", 15) + num("1", 3) + kana("ﾎﾝﾃﾝ", 15) + "1" + num("1234567", 7) + " ".repeat(17)),
                fit("2" + num("9998", 4) + kana("ﾃｽﾄｷﾞﾝｺｳ", 15) + num("123", 3) + kana("ｼﾝｼﾞﾕｸ", 15) + " ".repeat(4) + "1"
                        + num("7654321", 7) + kana("ﾔﾏﾀﾞ ﾀﾛｳ", 30) + num(amount, 10) + "0" + kana("", 10) + kana("", 10) + "7" + " " + " ".repeat(7)),
                fit("8" + num(Integer.toString(count), 6) + num(amount, 12) + " ".repeat(101)),
                fit("9" + " ".repeat(119)));
    }

    /*================================================================ BigDecimal と double */

    /** 0.1 を 3 回足す (double)。0.30000000000000004 になる。 */
    public static double doubleSum() {
        double d = 0;
        for (int i = 0; i < 3; i++) d += 0.1;
        return d;
    }

    /** 0.1 を 3 回足す (BigDecimal)。0.3 になる。 */
    public static BigDecimal decimalSum() {
        var d = BigDecimal.ZERO;
        for (int i = 0; i < 3; i++) d = d.add(new BigDecimal("0.1"));
        return d;
    }
}
