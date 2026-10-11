package buildquest.core;

import buildquest.TestSupport;
import buildquest.core.sim.BusinessSim;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 業務の再現 (承認ルート・消費税・仕訳・全銀・PBKDF2・ロック)。
 * 題材があれば、題材のクラスを読み込んで同じ答えになることも確かめる (題材には書き込まない)。
 */
class SimTest {

    static List<String> steps(String amount) {
        return BusinessSim.route(new BigDecimal(amount)).stream().map(BusinessSim.ApprovalRule::stepName).toList();
    }

    @Test
    void approvalRouteByAmount() {
        assertEquals(List.of("部門長承認", "経理確認"), steps("40600"));
        assertEquals(List.of("部門長承認", "経理確認"), steps("49999.99"));
        assertEquals(List.of("部門長承認", "経理確認", "役員承認"), steps("50000"));
        assertEquals(List.of("部門長承認", "経理確認", "役員承認"), steps("299999.99"));
        assertEquals(List.of("部門長承認", "経理確認", "経理部長承認", "役員承認"), steps("300000"));
        assertTrue(steps("49999.995").isEmpty(), "マスタの隙間 (49,999.99 と 50,000 の間) はルート無し");
    }

    @Test
    void approvalRulesEqualTheSeedSql() throws Exception {
        var r = TestSupport.subjectRoot();
        assumeTrue(r != null);
        var sql = Files.readString(r.resolve("db/02_master_seed.sql"), StandardCharsets.UTF_8);
        var m = Pattern.compile("\\(N'EXPENSE', N'([^']+)',\\s*([\\d.]+),\\s*([\\d.]+),\\s*(\\d+),\\s*N'([^']+)',\\s*N'([^']+)'").matcher(sql);
        var seed = new ArrayList<String>();
        while (m.find()) seed.add(m.group(1) + "|" + new BigDecimal(m.group(2)).stripTrailingZeros().toPlainString() + "|"
                + new BigDecimal(m.group(3)).stripTrailingZeros().toPlainString() + "|" + m.group(4) + "|" + m.group(5) + "|" + m.group(6));
        var mine = BusinessSim.EXPENSE_RULES.stream().map(x -> x.ruleName() + "|" + x.min().stripTrailingZeros().toPlainString() + "|"
                + x.max().stripTrailingZeros().toPlainString() + "|" + x.stepNo() + "|" + x.stepName() + "|" + x.approverType()).toList();
        assertEquals(seed, mine);
    }

    @Test
    void taxIsFlooredPerLine() {
        assertEquals(new BigDecimal("2600"), BusinessSim.taxIncluded(new BigDecimal("28600"), BusinessSim.RATE10));
        assertEquals(new BigDecimal("1090"), BusinessSim.taxIncluded(new BigDecimal("12000"), BusinessSim.RATE10));
        assertEquals(0, BusinessSim.taxIncluded(new BigDecimal("10"), BusinessSim.RATE10).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("90"), BusinessSim.taxIncluded(new BigDecimal("1000"), BusinessSim.RATE10));
    }

    @Test
    void taxMatchesTheSubjectTaxCalculator() throws Exception {
        var r = TestSupport.subjectRoot();
        assumeTrue(r != null && Files.isDirectory(r.resolve("target/classes")));
        try (var loader = TestSupport.subjectLoader()) {
            var taxClass = loader.loadClass("kikan.core.models.TaxClass");
            var calc = loader.loadClass("kikan.core.services.TaxCalculator");
            var tc = taxClass.getConstructor().newInstance();
            taxClass.getField("taxRate").set(tc, new BigDecimal("0.10"));
            taxClass.getField("isDeductible").set(tc, true);
            var method = calc.getMethod("calculate", BigDecimal.class, taxClass, boolean.class, BigDecimal.class);
            for (var amount : List.of("28600", "12000", "1", "99", "1234567", "40600")) {
                var res = method.invoke(null, new BigDecimal(amount), tc, true, BigDecimal.ZERO);
                var tax = (BigDecimal) res.getClass().getMethod("taxAmount").invoke(res);
                assertEquals(0, tax.compareTo(BusinessSim.taxIncluded(new BigDecimal(amount), BusinessSim.RATE10)), amount);
            }
        }
    }

    @Test
    void reimburseJournalBalances() {
        var lines = BusinessSim.reimburseJournal(BusinessSim.DEMO_EXPENSE);
        assertTrue(BusinessSim.isBalanced(lines));
        assertEquals(new BigDecimal("40600"), BusinessSim.sum(lines, "貸方"));
        assertEquals(new BigDecimal("3690"), lines.stream().filter(l -> l.account().equals("仮払消費税等")).findFirst().orElseThrow().amount());
        assertEquals(new BigDecimal("36910"), lines.getFirst().amount());
        assertEquals("未払金", lines.getLast().account());
    }

    @Test
    void unbalancedJournalIsDetected() {
        var lines = new ArrayList<>(BusinessSim.reimburseJournal(BusinessSim.DEMO_EXPENSE));
        lines.removeIf(l -> l.account().equals("仮払消費税等"));
        assertFalse(BusinessSim.isBalanced(lines));
    }

    @Test
    void zenginRecordsAre120BytesInShiftJis() {
        var recs = BusinessSim.zenginSample(1, BusinessSim.demoTotal());
        assertEquals(4, recs.size());
        for (var rec : recs) {
            assertEquals(120, rec.length());
            assertEquals(120, rec.getBytes(BusinessSim.shiftJis()).length, "半角カナは Shift_JIS で 1 バイト");
        }
        assertEquals(120, BusinessSim.ZENGIN_DATA_FIELDS.stream().mapToInt(BusinessSim.Field::length).sum());
        assertEquals("振込金額", BusinessSim.zenginFieldAt(80));
        assertEquals("受取人名", BusinessSim.zenginFieldAt(50));
        assertTrue(recs.get(1).substring(80, 90).equals("0000040600"));
        assertEquals("8000001000000040600", recs.get(2).substring(0, 19));
    }

    @Test
    void zenginMatchesTheSubjectZenginWriter() throws Exception {
        var r = TestSupport.subjectRoot();
        assumeTrue(r != null && Files.isDirectory(r.resolve("target/classes")));
        try (var loader = TestSupport.subjectLoader()) {
            var hc = loader.loadClass("kikan.core.services.ZenginHeader");
            var rc = loader.loadClass("kikan.core.services.ZenginRecord");
            var h = hc.getConstructor().newInstance();
            hc.getField("requestorCode").set(h, "123456789");
            hc.getField("requestorName").set(h, "ｻﾝﾌﾟﾙｸｳﾁﾖｳｾﾂﾋﾞ(ｶ");
            hc.getField("transferDate").set(h, LocalDate.of(2026, 10, 31));
            hc.getField("bankCode").set(h, "9999");
            hc.getField("bankName").set(h, "ｻﾝﾌﾟﾙｷﾞﾝｺｳ");
            hc.getField("branchCode").set(h, "1");
            hc.getField("branchName").set(h, "ﾎﾝﾃﾝ");
            hc.getField("accountType").set(h, "1");
            hc.getField("accountNo").set(h, "1234567");
            var d = rc.getConstructor().newInstance();
            rc.getField("bankCode").set(d, "9998");
            rc.getField("bankName").set(d, "ﾃｽﾄｷﾞﾝｺｳ");
            rc.getField("branchCode").set(d, "123");
            rc.getField("branchName").set(d, "ｼﾝｼﾞﾕｸ");
            rc.getField("accountType").set(d, "1");
            rc.getField("accountNo").set(d, "7654321");
            rc.getField("payeeName").set(d, "ﾔﾏﾀﾞ ﾀﾛｳ");
            rc.getField("amount").set(d, new BigDecimal("40600"));
            var w = loader.loadClass("kikan.core.services.ZenginWriter");
            var text = (String) w.getMethod("build", hc, List.class).invoke(null, h, List.of(d));
            var theirs = List.of(text.split("\r\n"));
            assertEquals(BusinessSim.zenginSample(1, new BigDecimal("40600")), theirs);
        }
    }

    @Test
    void pbkdf2EqualsJceAndTheSubject() throws Exception {
        var salt = new byte[16];
        for (int i = 0; i < 16; i++) salt[i] = (byte) (i * 7 + 3);
        var mine = BusinessSim.deriveKey("Kikan#2026", salt);
        var spec = new PBEKeySpec("Kikan#2026".toCharArray(), salt, BusinessSim.ITERATIONS, 256);
        var jce = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        assertArrayEquals(jce, mine);
        var r = TestSupport.subjectRoot();
        if (r != null && Files.isDirectory(r.resolve("target/classes"))) {
            try (var loader = TestSupport.subjectLoader()) {
                var ph = loader.loadClass("kikan.core.services.PasswordHasher");
                var theirs = (byte[]) ph.getMethod("derive", String.class, byte[].class).invoke(null, "Kikan#2026", salt);
                assertArrayEquals(theirs, mine, "題材の PasswordHasher.derive と同じ鍵");
                assertEquals(100_000, ph.getField("Iterations").getInt(null));
            }
        }
    }

    @Test
    void pbkdf2IsMeasured() {
        var m = BusinessSim.measurePbkdf2("x", new byte[16]);
        assertEquals(32, m.key().length);
        assertTrue(m.milliseconds() > 0);
    }

    @Test
    void lockAfterFiveFailures() {
        var now = LocalDateTime.of(2026, 10, 11, 9, 0);
        assertNull(BusinessSim.lockUntil(4, now));
        assertEquals(now.plusMinutes(15), BusinessSim.lockUntil(5, now));
    }

    @Test
    void invoiceRegistrationNumber() {
        assertTrue(BusinessSim.isValidInvoiceRegNo("T1234567890123"));
        assertTrue(BusinessSim.isValidInvoiceRegNo(" t1234567890123 "));
        assertFalse(BusinessSim.isValidInvoiceRegNo("T12345"));
        assertFalse(BusinessSim.isValidInvoiceRegNo("X1234567890123"));
        assertFalse(BusinessSim.isValidInvoiceRegNo(null));
    }

    @Test
    void bigDecimalVersusDouble() {
        assertNotEquals(0.3, BusinessSim.doubleSum());
        assertEquals("0.30000000000000004", Double.toString(BusinessSim.doubleSum()));
        assertEquals(0, BusinessSim.decimalSum().compareTo(new BigDecimal("0.3")));
        assertNotEquals(new BigDecimal("2.0"), new BigDecimal("2.00"));
    }
}
