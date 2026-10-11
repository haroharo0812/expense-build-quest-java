package buildquest.core;

import buildquest.TestSupport;
import buildquest.core.classfile.ClassFile;
import buildquest.core.classfile.Disassembler;
import buildquest.core.classfile.Opcodes;
import buildquest.core.facts.ProjectScanner;
import org.junit.jupiter.api.Test;

import java.io.UncheckedIOException;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** 自作の class ファイル読み取り器と逆アセンブラ (JDK のクラスと題材の実物で確かめる)。 */
class ClassFileTest {

    static byte[] jdkClass(Class<?> c) throws Exception {
        try (var in = c.getResourceAsStream(c.getSimpleName() + ".class")) {
            return in.readAllBytes();
        }
    }

    @Test
    void readsJdkObjectClass() throws Exception {
        var cf = ClassFile.parse(jdkClass(Object.class));
        assertEquals("java/lang/Object", cf.thisClass);
        assertNull(cf.superClass);
        assertEquals(Runtime.version().feature() + 44, cf.major, "JDK 自身のクラスは実行中の Java の版");
        assertNotNull(cf.method("hashCode"));
        assertNotNull(cf.method("<init>"));
    }

    /** 公式の java.lang.classfile API (JDK 24 で正式化) と、数えた命令の数が一致する。 */
    @Test
    void instructionCountsMatchTheClassFileApi() throws Exception {
        for (var c : List.of(String.class, java.util.HashMap.class, Character.class, java.math.BigDecimal.class, java.util.regex.Pattern.class)) {
            var bytes = jdkClass(c);
            var mine = ClassFile.parse(bytes);
            var model = java.lang.classfile.ClassFile.of().parse(bytes);
            assertEquals(model.constantPool().size(), mine.constantCount(), c + " の定数プールの数");
            assertEquals(model.methods().size(), mine.methods.size(), c + " のメソッド数");
            for (MethodModel mm : model.methods()) {
                var code = mm.findAttribute(java.lang.classfile.Attributes.code()).orElse(null);
                if (code == null) continue;
                long expected = ((CodeModel) code).elementStream().filter(e -> e instanceof Instruction).count();
                var name = mm.methodName().stringValue();
                var desc = mm.methodType().stringValue();
                var m = mine.methods.stream().filter(x -> x.name().equals(name) && x.descriptor().equals(desc)).findFirst().orElseThrow();
                assertEquals(expected, Disassembler.disassemble(mine, m).size(), c.getSimpleName() + "." + name + desc);
            }
        }
    }

    @Test
    void opcodeTableMatchesItself() {
        for (int i = 0; i < 202; i++) {
            assertNotNull(Opcodes.NAMES[i], "命令番号 " + i);
            assertEquals(i, Opcodes.opcodeOf(Opcodes.NAMES[i]));
        }
        assertEquals("invokedynamic", Opcodes.name(186));
        assertEquals("aload_<n>", Opcodes.sectionOf("aload_3"));
        assertEquals("if_icmp<cond>", Opcodes.sectionOf("if_icmpge"));
    }

    @Test
    void descriptorsBecomeJavaTypes() {
        assertEquals("(String, byte[]) → byte[]", Disassembler.methodSig("(Ljava/lang/String;[B)[B"));
        assertEquals("(int, long[][])", Disassembler.methodSig("(I[[J)V"));
        assertEquals("Map$Entry", Disassembler.typeOf("Ljava/util/Map$Entry;"));
        assertEquals("MessageDigest", Disassembler.simpleClass("java/security/MessageDigest"));
    }

    @Test
    void rejectsNonClassBytes() {
        assertThrows(UncheckedIOException.class, () -> ClassFile.parse(new byte[] {1, 2, 3, 4, 0, 0, 0, 0}));
    }

    /** その場で javac に翻訳させた class を読み、文字列連結とラムダの invokedynamic が見つかる。 */
    @Test
    void findsConcatAndLambdaBootstrapsInFreshlyCompiledCode() throws Exception {
        var javac = javax.tools.ToolProvider.getSystemJavaCompiler();
        assumeTrue(javac != null);
        var dir = Files.createTempDirectory("bqj-cf");
        var src = dir.resolve("Demo.java");
        Files.writeString(src, """
                class Demo {
                    static final int MAX = 5;
                    String m(long x) { return "回数" + MAX + "と" + x; }
                    Runnable r() { return () -> System.out.println("hi"); }
                }
                """);
        assertEquals(0, javac.run(null, null, null, "-d", dir.toString(), src.toString()));
        var cf = ClassFile.parse(Files.readAllBytes(dir.resolve("Demo.class")));
        var lines = Disassembler.lines(cf, "m");
        assertTrue(lines.stream().anyMatch(l -> l.contains("invokedynamic") && l.contains("makeConcatWithConstants")), lines.toString());
        int k = -1;
        for (int i = 0; i < cf.bootstraps.size(); i++) if (cf.bootstrapTarget(i).contains("StringConcatFactory")) k = i;
        assertTrue(k >= 0);
        assertEquals("回数5と\u0001", cf.bootstrapStringArgs(k).getFirst(), "定数 5 はレシピに焼き込まれる");
        assertTrue(cf.methods.stream().anyMatch(m -> m.name().startsWith("lambda$r$") && m.isSynthetic()));
    }

    @Test
    void subjectPasswordHasherBytecode() throws Exception {
        var root = TestSupport.subjectRoot();
        assumeTrue(root != null && Files.isRegularFile(root.resolve("target/classes").resolve(ProjectScanner.HASHER_CLASS)));
        var cf = ClassFile.parse(Files.readAllBytes(root.resolve("target/classes").resolve(ProjectScanner.HASHER_CLASS)));
        assertEquals(69, cf.major, "release 25 → major 69");
        var verify = Disassembler.lines(cf, "verify");
        assertTrue(verify.stream().anyMatch(l -> l.contains("invokestatic") && l.contains("MessageDigest.isEqual")), verify.toString());
        assertTrue(verify.getLast().contains("ireturn"));
        var derive = Disassembler.lines(cf, "derive");
        assertTrue(derive.stream().anyMatch(l -> l.contains("ldc") && l.endsWith("100000")), "Iterations は値で埋め込まれる");
        assertTrue(derive.stream().noneMatch(l -> l.contains("Iterations")));
        assertTrue(cf.poolLines(3).getFirst().startsWith("#1 "));
    }

    @Test
    void subjectAuthServiceConcatLambdaAndClinit() throws Exception {
        var root = TestSupport.subjectRoot();
        assumeTrue(root != null && Files.isRegularFile(root.resolve("target/classes").resolve(ProjectScanner.AUTH_CLASS)));
        var f = TestSupport.liveFacts();
        assertTrue(f.note("concat.recipe").startsWith("連続して5回失敗したため"), f.note("concat.recipe"));
        assertTrue(f.note("concat.recipe").contains("\u0001"));
        assertTrue(f.note("lambda.impl").contains("lambda$login$0"));
        assertTrue(f.note("lambda.bsm").contains("LambdaMetafactory"));
        var clinit = f.bc("clinit");
        assertTrue(clinit.stream().anyMatch(l -> l.contains("Duration.ofMinutes")));
        assertTrue(clinit.stream().anyMatch(l -> l.contains("putstatic") && l.contains("LockDuration")));
    }
}
