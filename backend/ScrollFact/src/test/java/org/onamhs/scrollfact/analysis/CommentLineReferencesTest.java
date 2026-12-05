package org.onamhs.scrollfact.analysis;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentLineReferencesTest {
    @Test void separatesUnpunctuatedActionsWithoutChangingOriginalOrArticleBoundaries() {
        String text="close vote where appropriate\r\n\r\nleave a comment (optional)\nif other abuse use custom flag 🚀\u2028마지막 줄";
        var input=new EvaluationInput(new DocumentInfo("https://example.com","댓글"),List.of(new Passage("comment-1","#c",text),new Passage("section-1","#p",text)),List.of());
        var normal=new GeminiQuoteReferences(input);var lines=new GeminiQuoteReferences(input,true);
        assertThat(lines.values().get("comment-1:s1").text()).isEqualTo("close vote where appropriate");
        assertThat(lines.values().get("comment-1:s2").text()).isEqualTo("leave a comment (optional)");
        assertThat(lines.values().get("comment-1:s3").text()).isEqualTo("if other abuse use custom flag 🚀");
        assertThat(lines.values().get("comment-1:all").text()).isEqualTo(text);
        var mapper=new ObjectMapper();var blocks=mapper.valueToTree(lines.blocks(input));
        var rebuilt=new StringBuilder();for(var segment:blocks.get(0).path("segments")) {
            rebuilt.append(segment.path("text").asText());
            if(segment.has("quoteRef")) assertThat(lines.values().get("comment-1:"+segment.path("quoteRef").asText()).text()).isEqualTo(segment.path("text").asText().strip());
        }
        assertThat(rebuilt.toString()).isEqualTo(text);
        assertThat(lines.blocks(input).get(1)).isEqualTo(normal.blocks(input).get(1));
        assertThat(lines.values().entrySet().stream().filter(e->e.getKey().startsWith("section-")).toList()).isEqualTo(normal.values().entrySet().stream().filter(e->e.getKey().startsWith("section-")).toList());
    }
    @Test void blankLinesNeverCreatePhantomReferences() {
        var input=new EvaluationInput(new DocumentInfo("https://example.com","공백"),List.of(new Passage("comment-1","#c","\r\n \n")),List.of());
        assertThat(new GeminiQuoteReferences(input,true).values().keySet()).containsExactly("comment-1:all");
    }
}
