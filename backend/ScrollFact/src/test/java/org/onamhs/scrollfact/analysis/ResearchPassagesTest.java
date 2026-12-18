package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ResearchPassagesTest {
 private final ObjectMapper mapper=new ObjectMapper();
 @Test void parserExportAndUnifiedRuntimeHaveSameSources() throws Exception {
  var data=mapper.readTree("""
    {"passages":[{"id":"section-1","selector":"article p","text":"질문"}],
     "comments":[{"id":"comment-1","selector":"#reply","text":"조건부 답변"}]}
    """);
  var sources=ResearchPassages.read(data,mapper);
  var runtime=mapper.createObjectNode().set("passages",mapper.valueToTree(sources));
  assertThat(ResearchPassages.read(runtime,mapper)).isEqualTo(sources);
  ((com.fasterxml.jackson.databind.node.ArrayNode)data.path("passages")).add(data.path("comments").get(0));
  assertThat(ResearchPassages.read(data,mapper)).isEqualTo(sources);
 }
 @Test void conflictingOrMisclassifiedCommentsFailInsteadOfSilentlyDisappearing() throws Exception {
  var data=mapper.readTree("""
    {"passages":[{"id":"comment-1","selector":"#a","text":"원문"}],
     "comments":[{"id":"comment-1","selector":"#b","text":"다른 원문"}]}
    """);
  assertThatThrownBy(()->ResearchPassages.read(data,mapper)).isInstanceOf(IllegalArgumentException.class);
  ((com.fasterxml.jackson.databind.node.ObjectNode)data.path("comments").get(0)).put("id","section-2");
  assertThatThrownBy(()->ResearchPassages.read(data,mapper)).isInstanceOf(IllegalArgumentException.class);
 }
}
