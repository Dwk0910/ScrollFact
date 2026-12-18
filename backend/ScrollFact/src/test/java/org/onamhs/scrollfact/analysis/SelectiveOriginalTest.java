package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class SelectiveOriginalTest {
 @Test void doesNotGenerateEveryParagraphAndKeepsUnavailableOpinionsSeparate() throws Exception {
  var input=new EvaluationInput(new DocumentInfo("https://example.org","원문"),List.of(new Passage("p1","p","원문 문장"),new Passage("comment-1","aside","댓글"),new Passage("image-1","img","그림 설명")),List.of());
  var reader=new OriginalContentAnalysis(i->{throw new AssertionError("No redundant source generation");},i->{throw new AssertionError("No per-paragraph retelling");},i->{throw new ApiFailure(429,"limited","limited");},i->new DocumentOverview.Completion("짧은 전체 맥락","model",1,2),false,i->new GroqContextReader.Completion(ContextGuard.reviewUnavailable(i),"model",1,2));
  var result=reader.analyze(input);
  assertThat(result.readingUnits()).isEmpty();
  assertThat(result.sourceBlocks()).extracting(ReaderModels.Block::kind).containsExactly("body","opinion","body");
  assertThat(result.commentInterpretations()).isEmpty();
  assertThat(result.overview()).isEqualTo("짧은 전체 맥락");
 }
}
