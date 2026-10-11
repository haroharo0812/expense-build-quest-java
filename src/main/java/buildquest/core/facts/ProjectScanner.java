package buildquest.core.facts;

import buildquest.core.classfile.ClassFile;
import buildquest.core.classfile.Disassembler;
import buildquest.core.lang.JavaSourceStats;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * expense-accounting-java のフォルダを読み、ゲーム中で見せる数字 (ファイル数・行数・パッケージ・
 * 依存 JAR・テーブル数) と、実際のソース・バイトコードを集める。読むだけで書き込みはしない。
 */
public final class ProjectScanner {
    private ProjectScanner() { }

    public static final String FOLDER = "expense-accounting-java";
    public static final String ENV = "BUILDQUEST_JAVA_SOURCE";

    /**
     * 題材フォルダを探す。環境変数 BUILDQUEST_JAVA_SOURCE → 実行ファイルの場所から上へたどって
     * 隣にある expense-accounting-java → デスクトップ\Calude の順。
     */
    public static Path locate(Path startDir) {
        var env = System.getenv(ENV);
        if (env != null && isRoot(Path.of(env))) return Path.of(env);

        var dir = startDir == null ? Path.of("").toAbsolutePath() : startDir.toAbsolutePath();
        while (dir != null) {
            var candidate = dir.resolve(FOLDER);
            if (isRoot(candidate)) return candidate;
            if (isRoot(dir)) return dir;
            dir = dir.getParent();
        }
        var home = Path.of(System.getProperty("user.home"));
        for (var desk : List.of(home.resolve("Desktop"), home.resolve("OneDrive").resolve("Desktop"),
                home.resolve("OneDrive").resolve("デスクトップ"))) {
            var p = desk.resolve("Calude").resolve(FOLDER);
            if (isRoot(p)) return p;
        }
        return null;
    }

    /** 実行中の JAR (または classes フォルダ) の場所。 */
    public static Path appLocation() {
        try {
            var p = Path.of(ProjectScanner.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return Files.isDirectory(p) ? p : p.getParent();
        } catch (Exception ex) {
            return Path.of("").toAbsolutePath();
        }
    }

    public static boolean isRoot(Path dir) {
        return dir != null && Files.isRegularFile(dir.resolve("pom.xml"))
                && Files.isDirectory(dir.resolve("src").resolve("main").resolve("java").resolve("kikan"));
    }

    /** 読めなければ控えを返す。 */
    public static ProjectFacts loadOrSnapshot(Path root) {
        if (root == null) root = locate(appLocation());
        if (root == null) return ProjectFacts.snapshot();
        try {
            return scan(root);
        } catch (Exception ex) {
            return ProjectFacts.snapshot();
        }
    }

    /*================================================================ 読み取り */

    public static ProjectFacts scan(Path root) throws IOException {
        var f = new ProjectFacts();
        f.sourceRoot = root.toString();
        f.live = true;
        f.scannedAt = LocalDate.now().toString();

        readSources(root, f);
        readPom(root, f);
        readSample(root, f);
        readLib(root, f);
        readClasses(root, f);
        readJar(root, f);
        readDb(root, f);
        readImage(f);
        return f;
    }

    /** src/main/java をパッケージごとに数える。src/test/java は件数と行数だけ。 */
    static void readSources(Path root, ProjectFacts f) throws IOException {
        var main = root.resolve("src/main/java");
        var byPkg = new TreeMap<String, int[]>();
        var features = new LinkedHashMap<String, Integer>();
        for (var k : JavaSourceStats.FEATURES.keySet()) features.put(k, 0);
        try (Stream<Path> s = Files.walk(main)) {
            for (var file : s.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                var rel = main.relativize(file.getParent()).toString().replace('\\', '.').replace('/', '.');
                var text = Files.readString(file, StandardCharsets.UTF_8);
                var acc = byPkg.computeIfAbsent(rel, k -> new int[2]);
                acc[0]++;
                acc[1] += countLines(text);
                JavaSourceStats.count(text, features);
            }
        }
        for (var e : byPkg.entrySet())
            f.packages.add(new ProjectFacts.PackageInfo(e.getKey(), e.getValue()[0], e.getValue()[1]));
        f.features.putAll(features);

        var test = root.resolve("src/test/java");
        if (Files.isDirectory(test)) {
            try (Stream<Path> s = Files.walk(test)) {
                for (var file : s.filter(p -> p.toString().endsWith(".java")).toList()) {
                    f.testFiles++;
                    f.testLines += countLines(Files.readString(file, StandardCharsets.UTF_8));
                }
            }
        }
    }

    /** 行数 (最後の行が改行で終わっていなくても 1 行と数える)。 */
    public static int countLines(String text) {
        if (text.isEmpty()) return 0;
        int n = 0;
        for (int i = 0; i < text.length(); i++)
            if (text.charAt(i) == '\n') n++;
        return text.endsWith("\n") ? n : n + 1;
    }

    /*---------------------------------------------------------------- pom.xml */

    static Element loadXml(Path file) throws Exception {
        var dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setNamespaceAware(false);
        try (var in = Files.newInputStream(file)) {
            return dbf.newDocumentBuilder().parse(in).getDocumentElement();
        }
    }

    static List<Element> children(Element parent, String name) {
        var out = new ArrayList<Element>();
        if (parent == null) return out;
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element e && e.getTagName().equals(name)) out.add(e);
        return out;
    }

    static Element child(Element parent, String name) {
        var list = children(parent, name);
        return list.isEmpty() ? null : list.get(0);
    }

    static String text(Element parent, String name) {
        var e = child(parent, name);
        return e == null ? "" : e.getTextContent().strip();
    }

    static String resolve(String v, Map<String, String> props) {
        var m = Pattern.compile("\\$\\{([^}]+)}").matcher(v);
        var sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(props.getOrDefault(m.group(1), m.group())));
        m.appendTail(sb);
        return sb.toString();
    }

    static void readPom(Path root, ProjectFacts f) {
        try {
            var pom = loadXml(root.resolve("pom.xml"));
            var props = new HashMap<String, String>();
            var pe = child(pom, "properties");
            if (pe != null)
                for (Node n = pe.getFirstChild(); n != null; n = n.getNextSibling())
                    if (n instanceof Element e) props.put(e.getTagName(), e.getTextContent().strip());
            f.groupId = text(pom, "groupId");
            f.artifactId = text(pom, "artifactId");
            f.version = text(pom, "version");
            props.put("project.version", f.version);
            f.release = props.getOrDefault("maven.compiler.release", "");
            var build = child(pom, "build");
            f.finalName = text(build, "finalName");
            for (var d : children(child(pom, "dependencies"), "dependency")) {
                f.dependencies.add(new ProjectFacts.Dependency(text(d, "groupId"), text(d, "artifactId"),
                        resolve(text(d, "version"), props), text(d, "scope"), text(d, "type")));
            }
            for (var p : children(child(build, "plugins"), "plugin"))
                f.plugins.add(text(p, "artifactId") + " " + text(p, "version"));
        } catch (Exception ex) {
            // pom が読めなくても、ほかの値は出す
        }
    }

    /*---------------------------------------------------------------- ソースの見本 */

    public static final String HASHER = "src/main/java/kikan/core/services/PasswordHasher.java";
    public static final String AUTH = "src/main/java/kikan/core/services/AuthService.java";

    static void readSample(Path root, ProjectFacts f) throws IOException {
        var hasher = root.resolve(HASHER);
        if (Files.isRegularFile(hasher)) {
            var all = Files.readAllLines(hasher, StandardCharsets.UTF_8);
            f.sampleSource.addAll(sampleOf(all));
            f.bytecode.put("src.verify", extractMethod(all, "public static boolean verify("));
            f.bytecode.put("src.derive", extractMethod(all, "public static byte[] derive("));
        }
        var auth = root.resolve(AUTH);
        if (Files.isRegularFile(auth)) {
            for (var line : Files.readAllLines(auth, StandardCharsets.UTF_8)) {
                if (line.contains("\"連続して\" + MaxFailedAttempts")) f.notes.put("src.concat", line.strip());
                if (line.contains("db.queryFirst(sql, r -> {") && !f.notes.containsKey("src.lambda"))
                    f.notes.put("src.lambda", line.strip());
                if (line.contains("LockDuration = Duration.ofMinutes")) f.notes.put("src.clinit", line.strip());
            }
        }
    }

    /**
     * package 行と、使う import 2 行 (MessageDigest / SecureRandom)、それから Javadoc から create メソッドの
     * 終わりまで。画面で打ち込んで見せる分。
     */
    public static List<String> sampleOf(List<String> all) {
        var out = new ArrayList<String>();
        int doc = -1, end = -1;
        for (int i = 0; i < all.size(); i++) {
            var l = all.get(i);
            if (l.startsWith("package ")) {
                out.add(l.stripTrailing());
                out.add("");
            }
            if (l.startsWith("import java.security.MessageDigest;") || l.startsWith("import java.security.SecureRandom;"))
                out.add(l.stripTrailing());
            if (doc < 0 && l.strip().startsWith("/**")) doc = i;
            if (l.contains("return new HashAndSalt(derive(password, salt), salt);")) {
                end = i + 1;
                break;
            }
        }
        if (doc < 0 || end < 0) return all.stream().limit(24).map(String::stripTrailing).toList();
        out.add("");
        for (int i = doc; i <= end && i < all.size(); i++) out.add(all.get(i).stripTrailing());
        return out;
    }

    /** start を含む行から、字下げが同じ「}」までを切り出す。 */
    public static List<String> extractMethod(List<String> all, String start) {
        var out = new ArrayList<String>();
        for (int i = 0; i < all.size(); i++) {
            if (!all.get(i).contains(start)) continue;
            var indent = all.get(i).length() - all.get(i).stripLeading().length();
            for (int j = i; j < all.size(); j++) {
                var l = all.get(j);
                out.add(l.length() >= indent && l.substring(0, indent).isBlank() ? l.substring(indent).stripTrailing() : l.strip());
                if (j > i && l.strip().equals("}") && l.length() - l.stripLeading().length() == indent) return out;
            }
        }
        return out;
    }

    /*---------------------------------------------------------------- 依存 JAR と依存の木 */

    static Path m2() {
        return Path.of(System.getProperty("user.home"), ".m2", "repository");
    }

    static Path pomPath(String g, String a, String v) {
        return m2().resolve(g.replace('.', '/')).resolve(a).resolve(v).resolve(a + "-" + v + ".pom");
    }

    /** pom の、テスト・provided・optional を除いた依存 (artifactId だけ)。dependencyManagement は見ない。 */
    public static List<String[]> declaredDeps(Path pom, boolean includeOptional) {
        var out = new ArrayList<String[]>();
        try {
            var p = loadXml(pom);
            for (var d : children(child(p, "dependencies"), "dependency")) {
                var scope = text(d, "scope");
                var optional = text(d, "optional").equals("true");
                if (scope.equals("test") || scope.equals("provided") || scope.equals("system") || scope.equals("import")) continue;
                if (optional && !includeOptional) continue;
                out.add(new String[] {text(d, "groupId"), text(d, "artifactId"), optional ? "optional" : scope});
            }
        } catch (Exception ex) {
            // 読めない pom は飛ばす
        }
        return out;
    }

    static void readLib(Path root, ProjectFacts f) throws IOException {
        var lib = root.resolve("target/lib");
        if (Files.isDirectory(lib)) {
            try (Stream<Path> s = Files.list(lib)) {
                s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".jar"))
                        .sorted(String.CASE_INSENSITIVE_ORDER).forEach(f.libJars::add);
            }
        }
        // 依存の木: 直接の依存 → それぞれの pom に書かれた依存 (lib にある JAR だけ)、を 3 段まで
        var seen = new HashSet<String>();
        var queue = new ArrayList<String[]>();   // {parent, groupId, artifactId, version}
        for (var d : f.directRuntime()) {
            queue.add(new String[] {"pom", d.groupId(), d.artifactId(), d.version()});
            if (Files.isRegularFile(pomPath(d.groupId(), d.artifactId(), d.version()))) f.m2Found.add(d.artifactId());
        }
        for (int depth = 0; depth < 4 && !queue.isEmpty(); depth++) {
            var next = new ArrayList<String[]>();
            for (var q : queue) {
                if (!seen.add(q[2])) continue;
                f.depTree.add(new ProjectFacts.Edge(q[0], q[2]));
                for (var c : declaredDeps(pomPath(q[1], q[2], q[3]), false)) {
                    var jar = jarOf(f.libJars, c[1]);
                    if (jar == null || seen.contains(c[1])) continue;
                    next.add(new String[] {q[2], c[0], c[1], jar.substring(c[1].length() + 1, jar.length() - 4)});
                }
            }
            queue = next;
        }
        for (var d : f.dependencies)
            if (d.artifactId().equals("mssql-jdbc"))
                f.optionalOfMssql = (int) declaredDeps(pomPath(d.groupId(), d.artifactId(), d.version()), true).stream()
                        .filter(x -> x[2].equals("optional")).count();
    }

    /** lib の中の、その artifactId の JAR (artifactId-版.jar)。 */
    static String jarOf(List<String> jars, String artifactId) {
        for (var j : jars)
            if (j.startsWith(artifactId + "-") && Character.isDigit(j.charAt(artifactId.length() + 1))) return j;
        return null;
    }

    /*---------------------------------------------------------------- .class */

    public static final String HASHER_CLASS = "kikan/core/services/PasswordHasher.class";
    public static final String AUTH_CLASS = "kikan/core/services/AuthService.class";
    public static final String PROGRAM_CLASS = "kikan/app/Program.class";

    static void readClasses(Path root, ProjectFacts f) throws IOException {
        var classes = root.resolve("target/classes");
        if (!Files.isDirectory(classes)) return;
        int lambdaMethods = 0, concat = 0, lambdaIndy = 0, objectMethods = 0, records = 0, clinit = 0;
        try (Stream<Path> s = Files.walk(classes)) {
            for (var p : s.filter(x -> x.toString().endsWith(".class")).toList()) {
                f.classFiles++;
                if (p.getFileName().toString().contains("$")) f.innerClasses++;
                try {
                    var cf = ClassFile.parse(Files.readAllBytes(p));
                    for (var m : cf.methods) {
                        if (m.name().startsWith("lambda$")) lambdaMethods++;
                        if (m.name().equals("<clinit>")) clinit++;
                    }
                    if (cf.attributes.contains("Record")) records++;
                    for (int k = 0; k < cf.bootstraps.size(); k++) {
                        var target = cf.bootstrapTarget(k);
                        if (target.contains("StringConcatFactory")) concat++;
                        else if (target.contains("LambdaMetafactory")) lambdaIndy++;
                        else if (target.contains("ObjectMethods")) objectMethods++;
                    }
                } catch (Exception ex) {
                    // 読めない class は数だけ
                }
            }
        }
        f.compilerMade.put("lambdaMethods", lambdaMethods);
        f.compilerMade.put("concatBootstraps", concat);
        f.compilerMade.put("lambdaBootstraps", lambdaIndy);
        f.compilerMade.put("objectMethodsBootstraps", objectMethods);
        f.compilerMade.put("records", records);
        f.compilerMade.put("clinit", clinit);

        var testClasses = root.resolve("target/test-classes");
        if (Files.isDirectory(testClasses))
            try (Stream<Path> s = Files.walk(testClasses)) {
                f.testClassFiles = (int) s.filter(x -> x.toString().endsWith(".class")).count();
            }

        var appDir = classes.resolve("kikan/app");
        if (Files.isDirectory(appDir))
            try (Stream<Path> s = Files.list(appDir)) {
                f.bytecode.put("appClasses", s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".class"))
                        .sorted().toList());
            }

        var hasher = classes.resolve(HASHER_CLASS);
        if (Files.isRegularFile(hasher)) {
            readHasher(ClassFile.parse(Files.readAllBytes(hasher)), f);
            f.bytecodeLive = true;
        }
        var auth = classes.resolve(AUTH_CLASS);
        if (Files.isRegularFile(auth)) readAuth(ClassFile.parse(Files.readAllBytes(auth)), f);
        var program = classes.resolve(PROGRAM_CLASS);
        if (Files.isRegularFile(program)) {
            var cf = ClassFile.parse(Files.readAllBytes(program));
            f.bytecode.put("main", Disassembler.lines(cf, "main"));
            var names = new ArrayList<String>();
            for (var m : cf.methods) names.add(m.name() + (m.isSynthetic() ? " (合成)" : ""));
            f.bytecode.put("programMethods", names);
        }
    }

    public static void readHasher(ClassFile cf, ProjectFacts f) {
        f.majorVersion = cf.major;
        f.minorVersion = cf.minor;
        f.poolCount = cf.constantCount();
        f.poolPreview.clear();
        f.poolPreview.addAll(cf.poolLines(14));
        f.bytecode.put("verify", Disassembler.lines(cf, "verify"));
        f.bytecode.put("derive", Disassembler.lines(cf, "derive"));
    }

    /** AuthService: 文字列連結の invokedynamic (レシピに 5 が入ったもの) とラムダ、static 初期化。 */
    public static void readAuth(ClassFile cf, ProjectFacts f) {
        var login = cf.method("login");
        var insns = Disassembler.disassemble(cf, login);
        for (int i = 0; i < insns.size(); i++) {
            var in = insns.get(i);
            if (in.bootstrap() < 0) continue;
            var target = cf.bootstrapTarget(in.bootstrap());
            if (target.contains("StringConcatFactory")) {
                var args = cf.bootstrapStringArgs(in.bootstrap());
                if (!args.isEmpty() && args.get(0).startsWith("連続して") && args.get(0).contains("分間ロック")) {
                    var lines = new ArrayList<String>();
                    for (int k = Math.max(0, i - 2); k <= i; k++) lines.add(insns.get(k).line());
                    f.bytecode.put("concat", lines);
                    f.notes.put("concat.recipe", args.get(0));
                    f.notes.put("concat.bsm", target);
                }
            } else if (target.contains("LambdaMetafactory") && !f.bytecode.containsKey("lambda")) {
                f.bytecode.put("lambda", List.of(in.line()));
                f.notes.put("lambda.bsm", target);
                var handles = cf.bootstrapHandleArgs(in.bootstrap());
                if (!handles.isEmpty()) f.notes.put("lambda.impl", handles.get(0));
            }
        }
        f.bytecode.put("clinit", Disassembler.lines(cf, "<clinit>"));
        var synth = new ArrayList<String>();
        for (var m : cf.methods)
            if (m.name().startsWith("lambda$"))
                synth.add(m.name() + Disassembler.methodSig(m.descriptor()) + (m.isSynthetic() ? "  [合成]" : ""));
        f.bytecode.put("lambdaMethods", synth);
    }

    /*---------------------------------------------------------------- JAR */

    static void readJar(Path root, ProjectFacts f) {
        var name = (f.finalName.isEmpty() ? f.artifactId + "-" + f.version : f.finalName) + ".jar";
        var jar = root.resolve("target").resolve(name);
        if (!Files.isRegularFile(jar)) return;
        try (var jf = new JarFile(jar.toFile())) {
            f.jarName = name;
            f.jarEntries = jf.size();
            var mf = jf.getManifest();
            if (mf != null) {
                f.jarMainClass = String.valueOf(mf.getMainAttributes().getValue("Main-Class"));
                var cp = mf.getMainAttributes().getValue("Class-Path");
                f.jarClassPath = cp == null ? 0 : cp.strip().split("\\s+").length;
            }
        } catch (IOException ex) {
            // 読めなければ出さない
        }
    }

    /*---------------------------------------------------------------- db/*.sql */

    static final Pattern CREATE_TABLE = Pattern.compile("^\\s*CREATE\\s+TABLE\\s+(?:dbo\\.)?\\[?(\\w+)]?",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
    static final Pattern CREATE_VIEW = Pattern.compile("^\\s*CREATE\\s+(?:OR\\s+ALTER\\s+)?VIEW\\s+(?:dbo\\.)?\\[?(\\w+)]?",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

    static void readDb(Path root, ProjectFacts f) throws IOException {
        var db = root.resolve("db");
        if (!Files.isDirectory(db)) return;
        var tables = new HashSet<String>();
        var views = new HashSet<String>();
        try (Stream<Path> s = Files.list(db)) {
            for (var file : s.filter(p -> p.toString().toLowerCase().endsWith(".sql")).toList()) {
                f.sqlFiles++;
                var sql = Files.readString(file, StandardCharsets.UTF_8);
                var m = CREATE_TABLE.matcher(sql);
                while (m.find()) tables.add(m.group(1).toLowerCase());
                m = CREATE_VIEW.matcher(sql);
                while (m.find()) views.add(m.group(1).toLowerCase());
            }
        }
        f.tables = tables.size();
        f.views = views.size();
    }

    /*---------------------------------------------------------------- 配置済みの app-image */

    public static Path imageDir() {
        var local = System.getenv("LOCALAPPDATA");
        return local == null ? null : Path.of(local, "Programs", "WorkflowKikanJava");
    }

    static void readImage(ProjectFacts f) {
        var dir = imageDir();
        if (dir == null) return;
        var release = dir.resolve("runtime").resolve("release");
        if (!Files.isRegularFile(release)) return;
        try {
            for (var line : Files.readAllLines(release, StandardCharsets.UTF_8)) {
                if (!line.startsWith("MODULES=")) continue;
                var mods = line.substring(8).replace("\"", "").strip().split("\\s+");
                f.imageModules = mods.length;
                f.imageHasLocaledata = List.of(mods).contains("jdk.localedata");
            }
            var cfg = dir.resolve("app").resolve("WorkflowKikanJava.cfg");
            if (Files.isRegularFile(cfg))
                for (var line : Files.readAllLines(cfg, StandardCharsets.UTF_8))
                    if (!line.isBlank() && f.imageCfg.size() < 6) f.imageCfg.add(line.strip());
            f.imageFound = true;
        } catch (IOException ex) {
            // 読めなければ出さない
        }
    }
}
