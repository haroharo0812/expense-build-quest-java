package buildquest.core.classfile;

import java.util.HashMap;
import java.util.Map;

/**
 * 命令の日本語の一言説明 (このゲームでの言い換え。正式な説明は公式資料室の JVMS 第 6 章の原文)。
 * JVM は「オペランドスタック」という積み木の山に値を積んだり下ろしたりして計算する。
 */
public final class OpcodeNotes {
    private OpcodeNotes() { }

    private static final Map<String, String> NOTES = new HashMap<>();

    static {
        for (int n = 0; n < 4; n++) {
            NOTES.put("aload_" + n, "ローカル変数 " + n + " 番の参照をスタックに積む");
            NOTES.put("iload_" + n, "ローカル変数 " + n + " 番の int をスタックに積む");
            NOTES.put("lload_" + n, "ローカル変数 " + n + " 番の long をスタックに積む");
            NOTES.put("astore_" + n, "スタックの参照をローカル変数 " + n + " 番にしまう");
            NOTES.put("istore_" + n, "スタックの int をローカル変数 " + n + " 番にしまう");
        }
        NOTES.put("aload", "指定した番号のローカル変数の参照をスタックに積む");
        NOTES.put("iload", "指定した番号のローカル変数の int をスタックに積む");
        NOTES.put("astore", "スタックの参照を、指定した番号のローカル変数にしまう");
        NOTES.put("istore", "スタックの int を、指定した番号のローカル変数にしまう");
        for (int n = 0; n <= 5; n++) NOTES.put("iconst_" + n, "int の " + n + " をスタックに積む");
        NOTES.put("iconst_m1", "int の -1 をスタックに積む");
        NOTES.put("lconst_0", "long の 0 をスタックに積む");
        NOTES.put("aconst_null", "null をスタックに積む");
        NOTES.put("bipush", "1 バイトで書ける小さな整数をスタックに積む");
        NOTES.put("sipush", "2 バイトで書ける整数をスタックに積む");
        NOTES.put("ldc", "定数プールの値 (数・文字列・クラス) をスタックに積む");
        NOTES.put("ldc_w", "定数プールの値をスタックに積む (番号が大きいとき)");
        NOTES.put("ldc2_w", "定数プールの long / double をスタックに積む");
        NOTES.put("ifnull", "スタックの参照が null なら指定の位置へ飛ぶ");
        NOTES.put("ifnonnull", "スタックの参照が null でなければ指定の位置へ飛ぶ");
        NOTES.put("ifeq", "スタックの int が 0 (false) なら飛ぶ");
        NOTES.put("ifne", "スタックの int が 0 でない (true) なら飛ぶ");
        NOTES.put("iflt", "スタックの int が 0 より小さければ飛ぶ");
        NOTES.put("ifge", "スタックの int が 0 以上なら飛ぶ");
        NOTES.put("ifgt", "スタックの int が 0 より大きければ飛ぶ");
        NOTES.put("ifle", "スタックの int が 0 以下なら飛ぶ");
        NOTES.put("if_icmpge", "2 つの int を比べ、前が後ろ以上なら飛ぶ");
        NOTES.put("if_icmple", "2 つの int を比べ、前が後ろ以下なら飛ぶ");
        NOTES.put("if_icmplt", "2 つの int を比べ、前が後ろより小さければ飛ぶ");
        NOTES.put("if_icmpgt", "2 つの int を比べ、前が後ろより大きければ飛ぶ");
        NOTES.put("if_icmpeq", "2 つの int が等しければ飛ぶ");
        NOTES.put("if_icmpne", "2 つの int が違えば飛ぶ");
        NOTES.put("if_acmpeq", "2 つの参照が同じものなら飛ぶ");
        NOTES.put("if_acmpne", "2 つの参照が別のものなら飛ぶ");
        NOTES.put("goto", "指定の位置へ飛ぶ");
        NOTES.put("ireturn", "スタックの int を戻り値にしてメソッドを抜ける");
        NOTES.put("areturn", "スタックの参照を戻り値にしてメソッドを抜ける");
        NOTES.put("lreturn", "スタックの long を戻り値にしてメソッドを抜ける");
        NOTES.put("return", "戻り値なしでメソッドを抜ける");
        NOTES.put("invokestatic", "static メソッドを呼ぶ (引数はスタックから取る)");
        NOTES.put("invokevirtual", "オブジェクトのメソッドを呼ぶ (実際の型のものが選ばれる)");
        NOTES.put("invokespecial", "コンストラクターや private・親クラスのメソッドを呼ぶ");
        NOTES.put("invokeinterface", "インターフェースのメソッドを呼ぶ");
        NOTES.put("invokedynamic", "呼び先を実行時に決める。初回にブートストラップメソッドが結び付ける");
        NOTES.put("getstatic", "static フィールドの値をスタックに積む");
        NOTES.put("putstatic", "スタックの値を static フィールドにしまう");
        NOTES.put("getfield", "オブジェクトのフィールドの値をスタックに積む");
        NOTES.put("putfield", "スタックの値をオブジェクトのフィールドにしまう");
        NOTES.put("new", "オブジェクトの入れ物を作る (中身はコンストラクターで入れる)");
        NOTES.put("dup", "スタックのいちばん上を複製する");
        NOTES.put("pop", "スタックのいちばん上を捨てる");
        NOTES.put("checkcast", "参照が指定の型か確かめる (違えば例外)");
        NOTES.put("instanceof", "参照が指定の型なら 1、違えば 0 を積む");
        NOTES.put("athrow", "例外を投げる");
        NOTES.put("arraylength", "配列の長さを積む");
        NOTES.put("newarray", "数や文字の配列を作る");
        NOTES.put("anewarray", "参照の配列を作る");
        NOTES.put("iadd", "2 つの int を足す");
        NOTES.put("isub", "int の引き算");
        NOTES.put("iinc", "ローカル変数の int に定数を足す (i++ など)");
        NOTES.put("baload", "byte 配列の要素を積む");
        NOTES.put("bastore", "byte 配列の要素にしまう");
        NOTES.put("ixor", "2 つの int の排他的論理和");
        NOTES.put("i2b", "int を byte に切り詰める");
        NOTES.put("ishr", "int を右にずらす (符号付き)");
        NOTES.put("iushr", "int を右にずらす (符号なし)");
    }

    /** 一言説明。無ければ空。 */
    public static String of(String mnemonic) {
        return NOTES.getOrDefault(mnemonic, "");
    }
}
