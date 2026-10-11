package buildquest.core.content;

import java.util.List;

/** 台本の部品 (コマ・クイズ・用語・ステージ)。 */
public final class Models {
    private Models() { }

    /**
     * 1 コマ分の解説。画面上のアニメーション (scene) と、下の会話窓に出す台詞の組。
     * 台詞の {key} は ProjectFacts の値 (と実行時に測った値) に置き換えて表示する。
     */
    public record Beat(String scene, String speaker, String text) { }

    /** ステージ終わりのクイズ 1 問。answer は choices の添字。 */
    public record QuizQuestion(String question, List<String> choices, int answer, String explanation) { }

    /** 図鑑に載る用語。クリアしたステージの用語だけ読める。 */
    public record Term(String word, String description, int stage) { }

    /** このステージが「ソース生成 / ビルド / 動作」のどこを扱うか。 */
    public enum Phase {
        SOURCE("ソース生成"), BUILD("ビルド"), RUN("動作");

        public final String label;

        Phase(String label) {
            this.label = label;
        }
    }

    public record Stage(int no, String title, String mapName, Phase phase, String goal,
                        List<Beat> beats, List<QuizQuestion> quiz, List<Term> terms) { }
}
