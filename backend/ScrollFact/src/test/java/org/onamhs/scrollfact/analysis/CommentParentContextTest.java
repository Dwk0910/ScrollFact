package org.onamhs.scrollfact.analysis;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CommentParentContextTest {
    @Test void preservesDirectParentsButDoesNotInferSiblingRepliesOrQuoteParents() {
        var document=Jsoup.parse("""
          <div class=comment><div class=comment-body id=a>원안에 찬성합니다.</div>
            <div class=comment><div class=comment-body id=b>그 조건은 반대합니다.</div>
              <div class=comment><div class=comment-body id=c>어떤 조건을 말하나요?</div></div>
            </div>
          </div>
          <div class=comment><div class=comment-body id=d>@작성자 저도요.
             <blockquote><div class=comment>다른 사람의 댓글 인용입니다.</div></blockquote>
          </div></div>
          """);
        var comments=CommentExtractor.extract(document);
        assertThat(comments).hasSize(4);
        assertThat(CommentParentContext.extract(document,comments)).containsExactlyInAnyOrderEntriesOf(Map.of("comment-2","comment-1","comment-3","comment-2"));
        assertThat(CommentParentContext.extract(document,List.of(comments.get(0),comments.get(2)))).isEmpty();
        assertThat(document.select("#b")).hasSize(1);
    }
    @Test void filtersBothEndsAndReadsOlderContextWithoutParents()throws Exception {
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of("comment-2","comment-1"));
        assertThat(context.forSourceIds(Set.of("comment-2")).commentParents()).isEmpty();
        assertThat(context.forSourceIds(Set.of("comment-1","comment-2")).commentParents()).isEqualTo(context.commentParents());
        var m=new ObjectMapper();
        assertThat(m.readValue("{\"publishedAt\":\"\",\"headings\":{},\"lists\":[],\"quotations\":[],\"sourceAuthors\":{}}",DocumentContext.class).commentParents()).isEmpty();
        assertThat(m.readValue(m.writeValueAsString(context),DocumentContext.class)).isEqualTo(context);
        assertThat(m.valueToTree(DocumentContext.empty()).has("commentParents")).isFalse();
    }
}
