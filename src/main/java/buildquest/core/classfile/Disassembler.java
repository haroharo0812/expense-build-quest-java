package buildquest.core.classfile;

import java.util.ArrayList;
import java.util.List;

/**
 * Code 属性のバイト列を 1 命令ずつ読み、人が読める形にする (javap -c の小さい版)。
 * 呼び先の型は記述子 (Ljava/lang/String;) を Java の書き方 (String) に直して短く見せる。
 */
public final class Disassembler {
    private Disassembler() { }

    /**
     * 1 命令。operand は画面に出す短い説明、cpIndex は定数プールの番号 (無ければ -1)、
     * bootstrap は invokedynamic のブートストラップ番号 (無ければ -1)。
     */
    public record Insn(int offset, int opcode, String mnemonic, String operand, int cpIndex, int bootstrap) {
        /** 「  12: invokestatic   PasswordHasher.derive(String, byte[]) → byte[]」の形。 */
        public String line() {
            return String.format("%4d: %-14s%s", offset, mnemonic, operand).stripTrailing();
        }
    }

    public static List<Insn> disassemble(ClassFile cf, ClassFile.Member m) {
        var out = new ArrayList<Insn>();
        if (m == null || m.code() == null) return out;
        var code = m.code();
        int pc = 0;
        while (pc < code.length) {
            int start = pc;
            int op = code[pc++] & 0xFF;
            var name = Opcodes.name(op);
            var kind = op < Opcodes.KINDS.length && Opcodes.KINDS[op] != null ? Opcodes.KINDS[op] : Opcodes.Kind.NONE;
            String operand = "";
            int cp = -1, bsm = -1;
            switch (kind) {
                case NONE -> { }
                case BYTE -> operand = Integer.toString(code[pc++]);
                case SHORT -> {
                    operand = Integer.toString((short) u2(code, pc));
                    pc += 2;
                }
                case LOCAL -> operand = Integer.toString(code[pc++] & 0xFF);
                case CP1 -> {
                    cp = code[pc++] & 0xFF;
                    operand = constantText(cf, cp);
                }
                case CP2 -> {
                    cp = u2(code, pc);
                    pc += 2;
                    operand = refText(cf, op, cp);
                }
                case IINC -> {
                    operand = (code[pc] & 0xFF) + ", " + code[pc + 1];
                    pc += 2;
                }
                case BRANCH2 -> {
                    operand = Integer.toString(start + (short) u2(code, pc));
                    pc += 2;
                }
                case BRANCH4 -> {
                    operand = Integer.toString(start + s4(code, pc));
                    pc += 4;
                }
                case INVOKEINTERFACE -> {
                    cp = u2(code, pc);
                    operand = refText(cf, op, cp);
                    pc += 4;
                }
                case INVOKEDYNAMIC -> {
                    cp = u2(code, pc);
                    pc += 4;
                    if (cf.pool[cp] instanceof ClassFile.DynamicC d) {
                        bsm = d.bootstrapIndex();
                        var nt = cf.nameAndType(d.nameAndTypeIndex());
                        int colon = nt.indexOf(':');
                        operand = "#" + bsm + " " + nt.substring(0, colon) + methodSig(nt.substring(colon + 1));
                    } else operand = "#" + cp;
                }
                case NEWARRAY -> operand = arrayType(code[pc++] & 0xFF);
                case MULTIANEWARRAY -> {
                    cp = u2(code, pc);
                    operand = simpleClass(cf.className(cp)) + " dim " + (code[pc + 2] & 0xFF);
                    pc += 3;
                }
                case TABLESWITCH -> {
                    pc = (pc + 3) & ~3;
                    int def = s4(code, pc);
                    int low = s4(code, pc + 4);
                    int high = s4(code, pc + 8);
                    pc += 12 + (high - low + 1) * 4;
                    operand = "{ " + low + "～" + high + ", default " + (start + def) + " }";
                }
                case LOOKUPSWITCH -> {
                    pc = (pc + 3) & ~3;
                    int def = s4(code, pc);
                    int n = s4(code, pc + 4);
                    pc += 8 + n * 8;
                    operand = "{ " + n + " 件, default " + (start + def) + " }";
                }
                case WIDE -> {
                    int op2 = code[pc++] & 0xFF;
                    int idx = u2(code, pc);
                    pc += 2;
                    if (op2 == 132) {
                        operand = Opcodes.name(op2) + " " + idx + ", " + (short) u2(code, pc);
                        pc += 2;
                    } else operand = Opcodes.name(op2) + " " + idx;
                }
            }
            out.add(new Insn(start, op, name, operand, cp, bsm));
        }
        return out;
    }

    public static List<String> lines(ClassFile cf, String methodName) {
        var m = cf.method(methodName);
        var out = new ArrayList<String>();
        for (var i : disassemble(cf, m)) out.add(i.line());
        return out;
    }

    /*---------------------------------------------------------------- 表示用の変換 */

    private static int u2(byte[] b, int i) {
        return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF);
    }

    private static int s4(byte[] b, int i) {
        return ((b[i] & 0xFF) << 24) | ((b[i + 1] & 0xFF) << 16) | ((b[i + 2] & 0xFF) << 8) | (b[i + 3] & 0xFF);
    }

    private static String arrayType(int t) {
        return switch (t) {
            case 4 -> "boolean";
            case 5 -> "char";
            case 6 -> "float";
            case 7 -> "double";
            case 8 -> "byte";
            case 9 -> "short";
            case 10 -> "int";
            case 11 -> "long";
            default -> "?" + t;
        };
    }

    /** ldc の値。文字列は "…" で囲む。 */
    public static String constantText(ClassFile cf, int cp) {
        var c = cf.pool[cp];
        return switch (c) {
            case ClassFile.StringC s -> "\"" + cf.utf8(s.utf8Index()).replace("\n", "\\n") + "\"";
            case ClassFile.IntC i -> Integer.toString(i.value());
            case ClassFile.LongC l -> l.value() + "L";
            case ClassFile.FloatC f -> f.value() + "f";
            case ClassFile.DoubleC d -> Double.toString(d.value());
            case ClassFile.ClassC k -> simpleClass(cf.utf8(k.nameIndex())) + ".class";
            case null -> "#" + cp;
            default -> cf.describe(cp);
        };
    }

    private static String refText(ClassFile cf, int op, int cp) {
        var c = cf.pool[cp];
        if (c instanceof ClassFile.Ref r) {
            var owner = simpleClass(cf.className(r.classIndex()));
            var nt = cf.nameAndType(r.nameAndTypeIndex());
            int colon = nt.indexOf(':');
            var name = nt.substring(0, colon);
            var desc = nt.substring(colon + 1);
            if (r.tag() == 9) return owner + "." + name + " : " + typeOf(desc);
            return owner + "." + name + methodSig(desc);
        }
        if (c instanceof ClassFile.ClassC k) return simpleClass(cf.utf8(k.nameIndex()));
        return constantText(cf, cp);
    }

    /** java/security/MessageDigest → MessageDigest、kikan/core/services/PasswordHasher$HashAndSalt → PasswordHasher$HashAndSalt */
    public static String simpleClass(String internal) {
        if (internal.startsWith("[")) return typeOf(internal);
        int slash = internal.lastIndexOf('/');
        return slash >= 0 ? internal.substring(slash + 1) : internal;
    }

    /** (Ljava/lang/String;[B)[B → (String, byte[]) → byte[] */
    public static String methodSig(String desc) {
        if (!desc.startsWith("(")) return " : " + typeOf(desc);
        int close = desc.indexOf(')');
        var params = new ArrayList<String>();
        int i = 1;
        while (i < close) {
            int end = typeEnd(desc, i);
            params.add(typeOf(desc.substring(i, end)));
            i = end;
        }
        var ret = typeOf(desc.substring(close + 1));
        return "(" + String.join(", ", params) + ")" + (ret.equals("void") ? "" : " → " + ret);
    }

    private static int typeEnd(String d, int i) {
        while (d.charAt(i) == '[') i++;
        if (d.charAt(i) == 'L') return d.indexOf(';', i) + 1;
        return i + 1;
    }

    /** 記述子 1 つを Java の型名に。 */
    public static String typeOf(String d) {
        int dims = 0;
        while (dims < d.length() && d.charAt(dims) == '[') dims++;
        var base = d.substring(dims);
        String t = switch (base.isEmpty() ? 'V' : base.charAt(0)) {
            case 'B' -> "byte";
            case 'C' -> "char";
            case 'D' -> "double";
            case 'F' -> "float";
            case 'I' -> "int";
            case 'J' -> "long";
            case 'S' -> "short";
            case 'Z' -> "boolean";
            case 'V' -> "void";
            case 'L' -> simpleClass(base.substring(1, base.length() - 1));
            default -> base;
        };
        return t + "[]".repeat(dims);
    }
}
