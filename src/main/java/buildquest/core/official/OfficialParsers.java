package buildquest.core.official;

import buildquest.core.official.OfficialData.Instruction;
import buildquest.core.official.OfficialData.Jep;
import buildquest.core.official.OfficialData.Release;
import buildquest.core.official.OfficialData.VersionRow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 公式ページ (HTML / XML) から必要なところだけを読み取る。
 * ページの形が変わっても落ちないよう、見つからない所は空のまま返す。
 */
public final class OfficialParsers {
    private OfficialParsers() { }

    /*================================================================ 共通 */

    /** タグを消し、文字参照を戻し、空白をまとめる。 */
    public static String text(String html) {
        // 文の中の飾り (強調・コード・リンク) は詰めて消し、それ以外のタグは空白にする
        var s = html.replaceAll("(?is)</?(span|em|code|a|i|b|strong|sub|sup|var|tt)(\s[^>]*)?>", "");
        s = s.replaceAll("(?s)<[^>]+>", " ");
        s = decode(s);
        return s.replaceAll("\\s+", " ").strip();
    }

    public static String decode(String s) {
        var m = Pattern.compile("&(#x[0-9a-fA-F]+|#\\d+|[a-zA-Z]+);").matcher(s);
        var sb = new StringBuilder();
        while (m.find()) {
            var e = m.group(1);
            String r;
            if (e.startsWith("#x")) r = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
            else if (e.startsWith("#")) r = new String(Character.toChars(Integer.parseInt(e.substring(1))));
            else r = switch (e) {
                case "amp" -> "&";
                case "lt" -> "<";
                case "gt" -> ">";
                case "quot" -> "\"";
                case "apos" -> "'";
                case "nbsp" -> " ";
                case "sect" -> "§";
                case "rarr" -> "→";
                case "le" -> "≤";
                case "ge" -> "≥";
                default -> m.group();
            };
            m.appendReplacement(sb, Matcher.quoteReplacement(r.equals(" ") ? " " : r));
        }
        m.appendTail(sb);
        return sb.toString().replace(' ', ' ');
    }

    /*================================================================ docs.oracle.com/javase/specs/ */

    /** 仕様書の索引から、JLS と JVMS の版の一覧 (昇順)。 */
    public static List<List<Integer>> specVersions(String html) {
        var jls = new TreeSet<Integer>();
        var jvms = new TreeSet<Integer>();
        var m = Pattern.compile("(jls|jvms)/se(\\d+)/html/index\\.html").matcher(html);
        while (m.find()) (m.group(1).equals("jls") ? jls : jvms).add(Integer.parseInt(m.group(2)));
        return List.of(new ArrayList<>(jls), new ArrayList<>(jvms));
    }

    /*================================================================ JVMS 第 6 章 */

    private static final Pattern SECTION = Pattern.compile("<div class=\"section-execution\" id=\"(jvms-6\\.5\\.[^\"]+)\">");
    private static final Pattern H3 = Pattern.compile("(?s)<h3 class=\"title\">(.*?)</h3>");
    private static final Pattern FORM = Pattern.compile("([a-z0-9_]+)\\s*=\\s*(\\d+)\\s*\\(0x[0-9a-fA-F]+\\)");

    /** 小見出し (Operation / Forms / Description …) の直後から、次の小見出しまで。 */
    private static String part(String chunk, String title) {
        int h = chunk.indexOf("<h4 class=\"title\">" + title + "</h4>");
        if (h < 0) return "";
        int next = chunk.indexOf("<h4 class=\"title\">", h + 10);
        return next < 0 ? chunk.substring(h) : chunk.substring(h, next);
    }

    private static String firstParagraph(String part) {
        var m = Pattern.compile("(?s)<p[^>]*>(.*?)</p>").matcher(part);
        return m.find() ? text(m.group(1)) : "";
    }

    /** 命令の一覧。aload_&lt;n&gt; の節は aload_0〜aload_3 に分けて登録する。 */
    public static Map<String, Instruction> instructions(String html) {
        var out = new LinkedHashMap<String, Instruction>();
        var m = SECTION.matcher(html);
        var starts = new ArrayList<int[]>();
        var ids = new ArrayList<String>();
        while (m.find()) {
            starts.add(new int[] {m.start()});
            ids.add(m.group(1));
        }
        for (int i = 0; i < starts.size(); i++) {
            int s = starts.get(i)[0];
            int e = i + 1 < starts.size() ? starts.get(i + 1)[0] : html.length();
            var chunk = html.substring(s, e);
            var h = H3.matcher(chunk);
            if (!h.find()) continue;
            var section = text(h.group(1));
            var operation = firstParagraph(part(chunk, "Operation"));
            var description = firstParagraph(part(chunk, "Description"));
            if (description.length() > 700) description = description.substring(0, 700) + " …";
            var forms = FORM.matcher(text(part(chunk, "Forms")));
            boolean any = false;
            while (forms.find()) {
                any = true;
                var mn = forms.group(1);
                out.putIfAbsent(mn, new Instruction(mn, Integer.parseInt(forms.group(2)), section, ids.get(i), operation, description));
            }
            if (!any) out.putIfAbsent(section, new Instruction(section, -1, section, ids.get(i), operation, description));
        }
        return out;
    }

    /*================================================================ JVMS 第 4 章 / 第 1 章 */

    /** 「major_version は 45 から 71 の範囲」の 2 つの数。見つからなければ null。 */
    public static int[] majorRange(String html) {
        var m = Pattern.compile("(?s)must be a value in the range\\s+(\\d+)\\s+through\\s+(\\d+)").matcher(text(html));
        return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    /** 表 1.2-A (Java SE の版と class ファイルの major)。 */
    public static List<VersionRow> versionTable(String html) {
        var out = new ArrayList<VersionRow>();
        int t = html.indexOf("1.2-A");
        if (t < 0) return out;
        int end = html.indexOf("</table>", t);
        var table = html.substring(t, end < 0 ? html.length() : end);
        var m = Pattern.compile("(?s)<tr>\\s*<td>(.*?)</td>\\s*<td>(.*?)</td>\\s*<td>(\\d+)</td>\\s*<td>(\\d+)</td>\\s*</tr>").matcher(table);
        while (m.find())
            out.add(new VersionRow(text(m.group(1)), text(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))));
        return out;
    }

    /*================================================================ openjdk.org */

    /** JDK プロジェクトのリリース一覧 (新しい順)。 */
    public static List<Release> releases(String html) {
        var out = new ArrayList<Release>();
        var m = Pattern.compile("<li><a href=\"(\\d+)/\">\\d+</a>\\s*\\(([^)]*)\\)</li>").matcher(html);
        while (m.find()) out.add(new Release(Integer.parseInt(m.group(1)), text(m.group(2))));
        return out;
    }

    /** JDK n のページの JEP 一覧 (番号と題名)。古いページ (JDK 10) の書き方にも合わせる。 */
    public static List<Jep> jeps(String html) {
        var out = new ArrayList<Jep>();
        var seen = new TreeSet<Integer>();
        var m = Pattern.compile("(?s)(\\d{3,4}):\\s*(?:</td>\\s*<td>)?\\s*<a href=\"[^\"]*?jeps/(\\d+)\"[^>]*>(.*?)</a>").matcher(html);
        while (m.find()) {
            int n = Integer.parseInt(m.group(2));
            if (seen.add(n)) out.add(new Jep(n, text(m.group(3))));
        }
        return out;
    }

    /*================================================================ Maven Central */

    public record Metadata(String latest, String release, String lastUpdated, List<String> versions) { }

    public static Metadata mavenMetadata(String xml) {
        var versions = new ArrayList<String>();
        var m = Pattern.compile("<version>([^<]+)</version>").matcher(xml);
        while (m.find()) versions.add(m.group(1).strip());
        return new Metadata(tag(xml, "latest"), tag(xml, "release"), tag(xml, "lastUpdated"), versions);
    }

    private static String tag(String xml, String name) {
        var m = Pattern.compile("<" + name + ">([^<]*)</" + name + ">").matcher(xml);
        return m.find() ? m.group(1).strip() : "";
    }

    private static final Pattern UNSTABLE = Pattern.compile("(?i)(alpha|beta|-rc|\\.rc|-m\\d|snapshot|preview|-ea)");

    /**
     * いちばん新しい安定版。used に .jre11 や .x64 のような後ろの印があれば、同じ印の版だけから選ぶ。
     * 版は数字の部分を数として比べる。
     */
    public static String latestStable(List<String> versions, String used) {
        var flavor = used == null ? "" : used.replaceFirst("^[0-9.]+", "");
        String best = null;
        for (var v : versions) {
            if (UNSTABLE.matcher(v).find()) continue;
            var f = v.replaceFirst("^[0-9.]+", "");
            if (!f.equals(flavor)) continue;
            if (best == null || compareVersions(v, best) > 0) best = v;
        }
        return best == null ? "" : best;
    }

    public static int compareVersions(String a, String b) {
        var pa = a.replaceFirst("[^0-9.].*$", "").split("\\.");
        var pb = b.replaceFirst("[^0-9.].*$", "").split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            long x = i < pa.length && !pa[i].isEmpty() ? Long.parseLong(pa[i]) : 0;
            long y = i < pb.length && !pb[i].isEmpty() ? Long.parseLong(pb[i]) : 0;
            if (x != y) return Long.compare(x, y);
        }
        return 0;
    }

    /*================================================================ java ランチャーの man ページ */

    /** 指定したオプションの説明 (最初の段落)。 */
    public static Map<String, String> javaOptions(String html, List<String> options) {
        var out = new LinkedHashMap<String, String>();
        for (var opt : options) {
            var m0 = Pattern.compile("<dt>(?:<span[^>]*>)?<code>" + Pattern.quote(opt) + "</code>").matcher(html);
            if (!m0.find()) continue;
            int i = m0.start();
            int dd = html.indexOf("<dd>", i);
            if (dd < 0) continue;
            int end = html.indexOf("</dd>", dd);
            var body = html.substring(dd + 4, end < 0 ? Math.min(html.length(), dd + 6000) : end).strip();
            String para;
            if (body.startsWith("<p>")) {
                var m = Pattern.compile("(?s)<p>(.*?)</p>").matcher(body);
                para = m.find() ? m.group(1) : body;
            } else {
                int p = body.indexOf("<p>");
                para = p > 0 ? body.substring(0, p) : body;
            }
            var t = text(para);
            if (!t.isEmpty()) out.put(opt, t.length() > 500 ? t.substring(0, 500) + " …" : t);
        }
        return out;
    }
}
