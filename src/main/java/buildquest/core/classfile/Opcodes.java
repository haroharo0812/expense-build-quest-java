package buildquest.core.classfile;

/**
 * JVM の命令表 (JVMS 第 6 章の 0〜201 番)。名前と、命令の後ろに続く値 (オペランド) の形。
 * 202 番以降 (breakpoint / impdep1 / impdep2) は class ファイルに現れないので載せない。
 */
public final class Opcodes {
    private Opcodes() { }

    /** オペランドの形。 */
    public enum Kind {
        NONE, BYTE, SHORT, LOCAL, CP1, CP2, IINC, BRANCH2, BRANCH4,
        INVOKEINTERFACE, INVOKEDYNAMIC, NEWARRAY, MULTIANEWARRAY, TABLESWITCH, LOOKUPSWITCH, WIDE
    }

    public static final String[] NAMES = new String[202];
    public static final Kind[] KINDS = new Kind[202];

    private static void def(int op, String name, Kind kind) {
        NAMES[op] = name;
        KINDS[op] = kind;
    }

    static {
        String[] simple0 = {"nop", "aconst_null", "iconst_m1", "iconst_0", "iconst_1", "iconst_2", "iconst_3", "iconst_4",
            "iconst_5", "lconst_0", "lconst_1", "fconst_0", "fconst_1", "fconst_2", "dconst_0", "dconst_1"};
        for (int i = 0; i < simple0.length; i++) def(i, simple0[i], Kind.NONE);
        def(16, "bipush", Kind.BYTE);
        def(17, "sipush", Kind.SHORT);
        def(18, "ldc", Kind.CP1);
        def(19, "ldc_w", Kind.CP2);
        def(20, "ldc2_w", Kind.CP2);
        String[] t = {"i", "l", "f", "d", "a"};
        for (int i = 0; i < 5; i++) def(21 + i, t[i] + "load", Kind.LOCAL);
        for (int i = 0; i < 5; i++)
            for (int n = 0; n < 4; n++) def(26 + i * 4 + n, t[i] + "load_" + n, Kind.NONE);
        String[] arrLoad = {"iaload", "laload", "faload", "daload", "aaload", "baload", "caload", "saload"};
        for (int i = 0; i < arrLoad.length; i++) def(46 + i, arrLoad[i], Kind.NONE);
        for (int i = 0; i < 5; i++) def(54 + i, t[i] + "store", Kind.LOCAL);
        for (int i = 0; i < 5; i++)
            for (int n = 0; n < 4; n++) def(59 + i * 4 + n, t[i] + "store_" + n, Kind.NONE);
        String[] arrStore = {"iastore", "lastore", "fastore", "dastore", "aastore", "bastore", "castore", "sastore"};
        for (int i = 0; i < arrStore.length; i++) def(79 + i, arrStore[i], Kind.NONE);
        String[] stack = {"pop", "pop2", "dup", "dup_x1", "dup_x2", "dup2", "dup2_x1", "dup2_x2", "swap"};
        for (int i = 0; i < stack.length; i++) def(87 + i, stack[i], Kind.NONE);
        String[] math = {"add", "sub", "mul", "div", "rem", "neg"};
        String[] num = {"i", "l", "f", "d"};
        for (int i = 0; i < math.length; i++)
            for (int n = 0; n < 4; n++) def(96 + i * 4 + n, num[n] + math[i], Kind.NONE);
        String[] bits = {"ishl", "lshl", "ishr", "lshr", "iushr", "lushr", "iand", "land", "ior", "lor", "ixor", "lxor"};
        for (int i = 0; i < bits.length; i++) def(120 + i, bits[i], Kind.NONE);
        def(132, "iinc", Kind.IINC);
        String[] conv = {"i2l", "i2f", "i2d", "l2i", "l2f", "l2d", "f2i", "f2l", "f2d", "d2i", "d2l", "d2f", "i2b", "i2c", "i2s"};
        for (int i = 0; i < conv.length; i++) def(133 + i, conv[i], Kind.NONE);
        String[] cmp = {"lcmp", "fcmpl", "fcmpg", "dcmpl", "dcmpg"};
        for (int i = 0; i < cmp.length; i++) def(148 + i, cmp[i], Kind.NONE);
        String[] br = {"ifeq", "ifne", "iflt", "ifge", "ifgt", "ifle", "if_icmpeq", "if_icmpne", "if_icmplt", "if_icmpge",
            "if_icmpgt", "if_icmple", "if_acmpeq", "if_acmpne", "goto", "jsr"};
        for (int i = 0; i < br.length; i++) def(153 + i, br[i], Kind.BRANCH2);
        def(169, "ret", Kind.LOCAL);
        def(170, "tableswitch", Kind.TABLESWITCH);
        def(171, "lookupswitch", Kind.LOOKUPSWITCH);
        String[] ret = {"ireturn", "lreturn", "freturn", "dreturn", "areturn", "return"};
        for (int i = 0; i < ret.length; i++) def(172 + i, ret[i], Kind.NONE);
        String[] refs = {"getstatic", "putstatic", "getfield", "putfield", "invokevirtual", "invokespecial", "invokestatic"};
        for (int i = 0; i < refs.length; i++) def(178 + i, refs[i], Kind.CP2);
        def(185, "invokeinterface", Kind.INVOKEINTERFACE);
        def(186, "invokedynamic", Kind.INVOKEDYNAMIC);
        def(187, "new", Kind.CP2);
        def(188, "newarray", Kind.NEWARRAY);
        def(189, "anewarray", Kind.CP2);
        def(190, "arraylength", Kind.NONE);
        def(191, "athrow", Kind.NONE);
        def(192, "checkcast", Kind.CP2);
        def(193, "instanceof", Kind.CP2);
        def(194, "monitorenter", Kind.NONE);
        def(195, "monitorexit", Kind.NONE);
        def(196, "wide", Kind.WIDE);
        def(197, "multianewarray", Kind.MULTIANEWARRAY);
        def(198, "ifnull", Kind.BRANCH2);
        def(199, "ifnonnull", Kind.BRANCH2);
        def(200, "goto_w", Kind.BRANCH4);
        def(201, "jsr_w", Kind.BRANCH4);
    }

    public static String name(int op) {
        return op >= 0 && op < NAMES.length && NAMES[op] != null ? NAMES[op] : "?" + op;
    }

    /** 命令名から番号。無ければ -1。 */
    public static int opcodeOf(String name) {
        for (int i = 0; i < NAMES.length; i++)
            if (name.equals(NAMES[i])) return i;
        return -1;
    }

    /**
     * JVMS の節の名前。aload_0〜aload_3 は 1 つの節「aload_&lt;n&gt;」にまとめて書かれている。
     */
    public static String sectionOf(String mnemonic) {
        if (mnemonic.matches("[ilfda]load_\\d") || mnemonic.matches("[ilfda]store_\\d"))
            return mnemonic.substring(0, mnemonic.length() - 1) + "<n>";
        if (mnemonic.matches("iconst_(m1|\\d)")) return "iconst_<i>";
        if (mnemonic.matches("[lfd]const_\\d")) return mnemonic.substring(0, mnemonic.length() - 1) + "<" + mnemonic.charAt(0) + ">";
        if (mnemonic.matches("if_icmp(eq|ne|lt|ge|gt|le)")) return "if_icmp<cond>";
        if (mnemonic.matches("if_acmp(eq|ne)")) return "if_acmp<cond>";
        if (mnemonic.matches("if(eq|ne|lt|ge|gt|le)")) return "if<cond>";
        if (mnemonic.matches("[fd]cmp[lg]")) return mnemonic.substring(0, mnemonic.length() - 1) + "<op>";
        return mnemonic;
    }
}
