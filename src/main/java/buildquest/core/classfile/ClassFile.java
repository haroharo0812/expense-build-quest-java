package buildquest.core.classfile;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 自作の class ファイル読み取り器 (JVMS 第 4 章のとおりに先頭から読む)。
 *
 * 0xCAFEBABE の印 → 版 (minor / major) → 定数プール → アクセス修飾子 → 自分と親のクラス →
 * インターフェース → フィールド → メソッド → 属性、の順に並んでいる。
 * クラスを読み込みも実行もせず、バイト列として調べるだけ。
 */
public final class ClassFile {

    /*---------------------------------------------------------------- 定数プールの項目 */

    /** 定数プールの 1 項目。tag は JVMS 表 4.4-B の番号。 */
    public sealed interface Constant permits Utf8, IntC, FloatC, LongC, DoubleC, ClassC, StringC, Ref, NameAndType,
            MethodHandleC, MethodTypeC, DynamicC, ModuleC, PackageC {
        int tag();
    }

    public record Utf8(String value) implements Constant { public int tag() { return 1; } }
    public record IntC(int value) implements Constant { public int tag() { return 3; } }
    public record FloatC(float value) implements Constant { public int tag() { return 4; } }
    public record LongC(long value) implements Constant { public int tag() { return 5; } }
    public record DoubleC(double value) implements Constant { public int tag() { return 6; } }
    public record ClassC(int nameIndex) implements Constant { public int tag() { return 7; } }
    public record StringC(int utf8Index) implements Constant { public int tag() { return 8; } }
    /** Fieldref (9) / Methodref (10) / InterfaceMethodref (11)。 */
    public record Ref(int tag, int classIndex, int nameAndTypeIndex) implements Constant { }
    public record NameAndType(int nameIndex, int descriptorIndex) implements Constant { public int tag() { return 12; } }
    public record MethodHandleC(int kind, int refIndex) implements Constant { public int tag() { return 15; } }
    public record MethodTypeC(int descriptorIndex) implements Constant { public int tag() { return 16; } }
    /** Dynamic (17) / InvokeDynamic (18)。 */
    public record DynamicC(int tag, int bootstrapIndex, int nameAndTypeIndex) implements Constant { }
    public record ModuleC(int nameIndex) implements Constant { public int tag() { return 19; } }
    public record PackageC(int nameIndex) implements Constant { public int tag() { return 20; } }

    public static String tagName(int tag) {
        return switch (tag) {
            case 1 -> "Utf8";
            case 3 -> "Integer";
            case 4 -> "Float";
            case 5 -> "Long";
            case 6 -> "Double";
            case 7 -> "Class";
            case 8 -> "String";
            case 9 -> "Fieldref";
            case 10 -> "Methodref";
            case 11 -> "InterfaceMethodref";
            case 12 -> "NameAndType";
            case 15 -> "MethodHandle";
            case 16 -> "MethodType";
            case 17 -> "Dynamic";
            case 18 -> "InvokeDynamic";
            case 19 -> "Module";
            case 20 -> "Package";
            default -> "?" + tag;
        };
    }

    /*---------------------------------------------------------------- メンバー・属性 */

    /** フィールドまたはメソッド。code はメソッドの Code 属性の命令列 (無ければ null)。 */
    public record Member(int access, String name, String descriptor, byte[] code, int maxStack, int maxLocals,
                         List<String> attributes) {
        public boolean isSynthetic() {
            return (access & 0x1000) != 0;
        }

        public boolean isStatic() {
            return (access & 0x0008) != 0;
        }
    }

    /** BootstrapMethods 属性の 1 件 (invokedynamic の結び付け方)。 */
    public record Bootstrap(int methodHandleIndex, List<Integer> arguments) { }

    public final int minor;
    public final int major;
    /** 定数プール。0 番は使わない。Long / Double の次の番号は null (JVMS 4.4.5)。 */
    public final Constant[] pool;
    public final int access;
    public final String thisClass;
    public final String superClass;
    public final List<String> interfaces = new ArrayList<>();
    public final List<Member> fields = new ArrayList<>();
    public final List<Member> methods = new ArrayList<>();
    public final List<String> attributes = new ArrayList<>();
    public final List<Bootstrap> bootstraps = new ArrayList<>();
    public final List<String> innerClasses = new ArrayList<>();
    public String sourceFile;
    public final int size;

    public static final int MAGIC = 0xCAFEBABE;

    private ClassFile(byte[] bytes) throws IOException {
        size = bytes.length;
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        int magic = in.readInt();
        if (magic != MAGIC) throw new IOException("class ファイルではありません (先頭が CAFEBABE でない)");
        minor = in.readUnsignedShort();
        major = in.readUnsignedShort();
        int count = in.readUnsignedShort();
        pool = new Constant[count];
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            pool[i] = switch (tag) {
                case 1 -> new Utf8(in.readUTF());   // 修正 UTF-8 (JVMS 4.4.7) は readUTF と同じ形式
                case 3 -> new IntC(in.readInt());
                case 4 -> new FloatC(in.readFloat());
                case 5 -> new LongC(in.readLong());
                case 6 -> new DoubleC(in.readDouble());
                case 7 -> new ClassC(in.readUnsignedShort());
                case 8 -> new StringC(in.readUnsignedShort());
                case 9, 10, 11 -> new Ref(tag, in.readUnsignedShort(), in.readUnsignedShort());
                case 12 -> new NameAndType(in.readUnsignedShort(), in.readUnsignedShort());
                case 15 -> new MethodHandleC(in.readUnsignedByte(), in.readUnsignedShort());
                case 16 -> new MethodTypeC(in.readUnsignedShort());
                case 17, 18 -> new DynamicC(tag, in.readUnsignedShort(), in.readUnsignedShort());
                case 19 -> new ModuleC(in.readUnsignedShort());
                case 20 -> new PackageC(in.readUnsignedShort());
                default -> throw new IOException("知らない定数プールの種類 tag=" + tag + " (#" + i + ")");
            };
            if (tag == 5 || tag == 6) i++;   // 8 バイトの定数は 2 枠を使う
        }
        access = in.readUnsignedShort();
        thisClass = className(in.readUnsignedShort());
        int sup = in.readUnsignedShort();
        superClass = sup == 0 ? null : className(sup);
        int ni = in.readUnsignedShort();
        for (int i = 0; i < ni; i++) interfaces.add(className(in.readUnsignedShort()));
        int nf = in.readUnsignedShort();
        for (int i = 0; i < nf; i++) fields.add(readMember(in));
        int nm = in.readUnsignedShort();
        for (int i = 0; i < nm; i++) methods.add(readMember(in));
        int na = in.readUnsignedShort();
        for (int i = 0; i < na; i++) {
            var name = utf8(in.readUnsignedShort());
            int len = in.readInt();
            var body = in.readNBytes(len);
            attributes.add(name);
            var a = new DataInputStream(new ByteArrayInputStream(body));
            switch (name) {
                case "SourceFile" -> sourceFile = utf8(a.readUnsignedShort());
                case "BootstrapMethods" -> {
                    int n = a.readUnsignedShort();
                    for (int k = 0; k < n; k++) {
                        int mh = a.readUnsignedShort();
                        int argc = a.readUnsignedShort();
                        var args = new ArrayList<Integer>();
                        for (int j = 0; j < argc; j++) args.add(a.readUnsignedShort());
                        bootstraps.add(new Bootstrap(mh, args));
                    }
                }
                case "InnerClasses" -> {
                    int n = a.readUnsignedShort();
                    for (int k = 0; k < n; k++) {
                        int inner = a.readUnsignedShort();
                        a.readUnsignedShort();
                        a.readUnsignedShort();
                        a.readUnsignedShort();
                        innerClasses.add(className(inner));
                    }
                }
                default -> { }
            }
        }
    }

    private Member readMember(DataInputStream in) throws IOException {
        int acc = in.readUnsignedShort();
        var name = utf8(in.readUnsignedShort());
        var desc = utf8(in.readUnsignedShort());
        int na = in.readUnsignedShort();
        byte[] code = null;
        int maxStack = 0, maxLocals = 0;
        var names = new ArrayList<String>();
        for (int i = 0; i < na; i++) {
            var an = utf8(in.readUnsignedShort());
            int len = in.readInt();
            var body = in.readNBytes(len);
            names.add(an);
            if (an.equals("Code")) {
                var c = new DataInputStream(new ByteArrayInputStream(body));
                maxStack = c.readUnsignedShort();
                maxLocals = c.readUnsignedShort();
                int codeLen = c.readInt();
                code = c.readNBytes(codeLen);
            }
        }
        return new Member(acc, name, desc, code, maxStack, maxLocals, names);
    }

    public static ClassFile parse(byte[] bytes) {
        try {
            return new ClassFile(bytes);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /*---------------------------------------------------------------- 引き出し */

    public int constantCount() {
        return pool.length;
    }

    public String utf8(int index) {
        return pool[index] instanceof Utf8 u ? u.value() : "#" + index;
    }

    /** Class 定数の名前 (java/lang/String の形)。 */
    public String className(int index) {
        return pool[index] instanceof ClassC c ? utf8(c.nameIndex()) : "#" + index;
    }

    public Member method(String name) {
        for (var m : methods)
            if (m.name().equals(name)) return m;
        return null;
    }

    public List<Member> methods(String name) {
        return methods.stream().filter(m -> m.name().equals(name)).toList();
    }

    /** 「名前:記述子」 */
    public String nameAndType(int index) {
        return pool[index] instanceof NameAndType nt ? utf8(nt.nameIndex()) + ":" + utf8(nt.descriptorIndex()) : "#" + index;
    }

    /** javap と同じ書き方の、定数 1 件の説明 (java/lang/Object."&lt;init&gt;":()V など)。 */
    public String describe(int index) {
        if (index <= 0 || index >= pool.length || pool[index] == null) return "#" + index;
        var c = pool[index];
        return switch (c) {
            case Utf8 u -> u.value();
            case IntC v -> Integer.toString(v.value());
            case FloatC v -> v.value() + "f";
            case LongC v -> v.value() + "l";
            case DoubleC v -> v.value() + "d";
            case ClassC v -> utf8(v.nameIndex());
            case StringC v -> utf8(v.utf8Index());
            case Ref r -> className(r.classIndex()) + "." + nameAndType(r.nameAndTypeIndex());
            case NameAndType nt -> utf8(nt.nameIndex()) + ":" + utf8(nt.descriptorIndex());
            case MethodHandleC mh -> handleKind(mh.kind()) + " " + describe(mh.refIndex());
            case MethodTypeC mt -> utf8(mt.descriptorIndex());
            case DynamicC d -> "#" + d.bootstrapIndex() + ":" + nameAndType(d.nameAndTypeIndex());
            case ModuleC m -> utf8(m.nameIndex());
            case PackageC p -> utf8(p.nameIndex());
        };
    }

    public static String handleKind(int kind) {
        return switch (kind) {
            case 1 -> "REF_getField";
            case 2 -> "REF_getStatic";
            case 3 -> "REF_putField";
            case 4 -> "REF_putStatic";
            case 5 -> "REF_invokeVirtual";
            case 6 -> "REF_invokeStatic";
            case 7 -> "REF_invokeSpecial";
            case 8 -> "REF_newInvokeSpecial";
            case 9 -> "REF_invokeInterface";
            default -> "REF_?" + kind;
        };
    }

    /** 定数プールの先頭から n 件を javap 風に並べる (#1 = Methodref  java/lang/Object."&lt;init&gt;":()V)。 */
    public List<String> poolLines(int max) {
        var out = new ArrayList<String>();
        for (int i = 1; i < pool.length && out.size() < max; i++) {
            if (pool[i] == null) continue;
            out.add(String.format("#%-3d = %-12s %s", i, tagName(pool[i].tag()), describe(i)));
        }
        return out;
    }

    /** ブートストラップメソッド k 番の説明 (呼び先と引数)。 */
    public String bootstrapTarget(int k) {
        if (k < 0 || k >= bootstraps.size()) return "?";
        return describe(bootstraps.get(k).methodHandleIndex());
    }

    /** ブートストラップメソッドの文字列の引数 (StringConcatFactory のレシピなど)。 */
    public List<String> bootstrapStringArgs(int k) {
        var out = new ArrayList<String>();
        if (k < 0 || k >= bootstraps.size()) return out;
        for (int a : bootstraps.get(k).arguments())
            if (pool[a] instanceof StringC s) out.add(utf8(s.utf8Index()));
        return out;
    }

    /** ブートストラップメソッドの引数の中のメソッドハンドル (ラムダの本体など)。 */
    public List<String> bootstrapHandleArgs(int k) {
        var out = new ArrayList<String>();
        if (k < 0 || k >= bootstraps.size()) return out;
        for (int a : bootstraps.get(k).arguments())
            if (pool[a] instanceof MethodHandleC) out.add(describe(a));
        return out;
    }

    /** クラスファイルの major 版から Java の版 (major 45 = 1.1、49 = 5、69 = 25)。 */
    public static String javaVersionOf(int major) {
        if (major >= 49) return Integer.toString(major - 44);
        return switch (major) {
            case 45 -> "1.0.2 / 1.1";
            case 46 -> "1.2";
            case 47 -> "1.3";
            case 48 -> "1.4";
            default -> "?";
        };
    }
}
