package buildquest.core.lang;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * この PC の javac (javax.tools) に、わざと間違えたソースを渡して本物のエラーを出させる。
 * 出力はメモリの中だけで、ファイルは書かない。javac が無い実行環境では null を返す。
 */
public final class JavacProbe {
    private JavacProbe() { }

    public static final String SOURCE = """
            class Example {
                void m() {
                    String s = 1;
                }
            }
            """;

    /** javac の答え。line はエラーの行、code は javac の内部の名前 (compiler.err.…)。 */
    public record Result(boolean success, String message, String code, long line, long column) { }

    public static Result compileBroken() {
        return compile(SOURCE);
    }

    public static Result compile(String source) {
        try {
            var javac = ToolProvider.getSystemJavaCompiler();
            if (javac == null) return null;
            var diags = new DiagnosticCollector<JavaFileObject>();
            var src = new SimpleJavaFileObject(URI.create("string:///Example.java"), JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            };
            StandardJavaFileManager std = javac.getStandardFileManager(diags, Locale.JAPAN, null);
            // .class はメモリに捨てる (ディスクに書かない)
            var fm = new ForwardingJavaFileManager<>(std) {
                @Override
                public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind,
                                                           javax.tools.FileObject sibling) {
                    return new SimpleJavaFileObject(URI.create("mem:///" + className.replace('.', '/') + kind.extension), kind) {
                        @Override
                        public OutputStream openOutputStream() {
                            return new ByteArrayOutputStream();
                        }
                    };
                }
            };
            boolean ok = javac.getTask(null, fm, diags, List.of("-proc:none"), null, List.of(src)).call();
            for (var d : diags.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR)
                    return new Result(false, d.getMessage(Locale.JAPAN), d.getCode(), d.getLineNumber(), d.getColumnNumber());
            }
            return new Result(ok, "", "", 0, 0);
        } catch (Throwable ex) {
            return null;
        }
    }
}
