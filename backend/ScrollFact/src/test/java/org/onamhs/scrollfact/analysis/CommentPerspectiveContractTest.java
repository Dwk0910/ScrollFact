package org.onamhs.scrollfact.analysis;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

class CommentPerspectiveContractTest {
    private final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/thread","질문과 제안"),List.of(
        new Passage("section-1","article","새 규칙을 제안합니다."),
        new Passage("comment-1","c1","기존 규칙을 수정하면 좋겠습니다."),
        new Passage("comment-2","c2","언제부터 바뀌나요?")),List.of());
    private List<Block> blocks(){return input.passages().stream().map(p->new Block(p.id(),p.id().startsWith("comment-")?"opinion":"body","제목",p.text(),List.of())).toList();}
    private Entry entry(String id,String quote){return new Entry(id,quote,"이유가 명시되지 않았습니다.");}
    private Perspective group(Entry...entries){return new Perspective("구현 제안과 확인 요청",List.of(entries));}
    @Test void providerSchemaOnlyPermitsCommentsWhenCollected() {
        var schema=new GeminiQuoteReferences(input).schema(new ObjectMapper(),input);
        assertThat(schema.at("/properties/perspectives/items/properties/entries/items/properties/blockId/enum").toString()).isEqualTo("[\"comment-1\",\"comment-2\"]");
    }
    @Test void requiresEachCommentOnceAndRejectsArticleContamination() {
        var first=entry("comment-1","기존 규칙");var second=entry("comment-2","언제부터");
        assertThatCode(()->ReaderContract.validate(new Output(blocks(),List.of(group(first,second))),input)).doesNotThrowAnyException();
        assertThatThrownBy(()->ReaderContract.validate(new Output(blocks(),List.of(group(first))),input)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("MISSING_PERSPECTIVE");
        assertThatThrownBy(()->ReaderContract.validate(new Output(blocks(),List.of(group(first,second,entry("section-1","새 규칙")))),input)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("PERSPECTIVE_SCOPE");
        assertThatThrownBy(()->ReaderContract.validate(new Output(blocks(),List.of(group(first,second),group(entry("comment-1","수정하면")))),input)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("DUPLICATE_PERSPECTIVE");
    }
    @Test void noCommentsKeepsArticleQuotationPath() {
        var articleOnly=new EvaluationInput(input.document(),List.of(input.passages().get(0)),List.of());
        assertThatCode(()->ReaderContract.validate(new Output(List.of(blocks().get(0)),List.of(group(entry("section-1","새 규칙")))),articleOnly)).doesNotThrowAnyException();
    }
}
