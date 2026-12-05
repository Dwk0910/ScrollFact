package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class PerspectiveClusterReplayTest {
    final ObjectMapper mapper=new ObjectMapper();
    @Test void htmlCodeReferencesMatchTheProductionReferenceTable() throws Exception {
        String code="value ? left : right";
        String text="앞의 설명입니다. "+code+" 뒤의 설명입니다. 마지막 설명입니다.";
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of(),List.of(),
            List.of(new SourceMarkup("comment-1","code",code,text.indexOf(code),text.indexOf(code)+code.length())));
        var input=new EvaluationInput(new DocumentInfo("https://example.org","코드"),
            List.of(new Passage("comment-1","#c",text)),List.of(),List.of(),p->{},context);
        var readings=mapper.createObjectNode();
        readings.putObject("comment-1").put("target","코드").put("position","설명")
            .put("reason","").put("qualification","").put("ownQuoteRef","all");
        var data=PerspectiveClusterReplay.data(input,readings,mapper);
        assertThat(data.path("blocks")).isEqualTo(mapper.valueToTree(new GeminiQuoteReferences(input).blocks(input)));
        assertThat(data.at("/context/markup/0/text").asText()).isEqualTo(code);
    }
    @Test void teachingExamplesUseCurrentContractAndExactEvidence()throws Exception {
        var pack=mapper.readTree(getClass().getResourceAsStream("/perspective-cluster/teaching-examples.json"));
        assertThat(pack.path("examples")).hasSize(2);
        for(var example:pack.path("examples")) {
            var data=example.path("case");var passages=new ArrayList<Passage>();
            for(var p:data.path("passages"))passages.add(mapper.treeToValue(p,Passage.class));
            var input=ReferenceReaderResearch.input(data,passages,mapper);
            var result=PerspectiveClusterReplay.validate(example.path("output"),input,data.path("commentReadings"),mapper);
            int count=0;for(var group:result)count+=group.path("entries").size();
            assertThat(count).isEqualTo(passages.size()-1);
            var modelData=PerspectiveClusterReplay.data(input,data.path("commentReadings"),mapper);
            assertThat(modelData.has("contrastiveReview")).isFalse();
            String source=passages.stream().map(Passage::text).collect(java.util.stream.Collectors.joining("\n"));
            for(var review:example.path("contrastiveReview"))for(var quote:review.path("sourceEvidence"))
                assertThat(source).contains(quote.asText());
        }
        var first=pack.path("examples").get(0).path("output").path("commentAssignments");
        assertThat(first.path("comment-1").path("groupId")).isEqualTo(first.path("comment-2").path("groupId"));
        assertThat(first.path("comment-3").path("groupId")).isNotEqualTo(first.path("comment-1").path("groupId"));
    }
    @Test void reusesExactProductionStageWithoutChangingReadingsOrOutputs()throws Exception {
        var fixture=mapper.readTree(getClass().getResourceAsStream("/perspective-cluster/saved-stage.json"));
        var data=fixture.path("case");var passages=new ArrayList<Passage>();
        for(var p:data.path("passages"))passages.add(mapper.treeToValue(p,Passage.class));
        var input=ReferenceReaderResearch.input(data,passages,mapper);
        var readings=data.path("commentReadings");var saved=fixture.deepCopy();
        assertThat(PerspectiveClusterReplay.data(input,readings,mapper))
            .isEqualTo(mapper.readTree(fixture.at("/request/contents/0/parts/0/text").asText()));
        assertThat(PerspectiveClusterReplay.schema(input,mapper)).isEqualTo(fixture.at("/request/generationConfig/responseJsonSchema"));
        var result=PerspectiveClusterReplay.validate(fixture.path("output"),input,readings,mapper);
        assertThat(result.isArray()).isTrue();
        assertThat(fixture).isEqualTo(saved);
        // The known semantic mistake passes structural checks: never count this as a quality success.
        var broken=fixture.path("output").deepCopy();
        ((ObjectNode)broken.path("commentAssignments")).remove("comment-3");
        assertThatThrownBy(()->PerspectiveClusterReplay.validate(broken,input,readings,mapper)).isInstanceOf(IllegalArgumentException.class);
        var foreign=readings.deepCopy();((ObjectNode)foreign.path("comment-3")).put("ownQuoteRef","comment-2:all");
        assertThatThrownBy(()->PerspectiveClusterReplay.data(input,foreign,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var extra=fixture.path("output").deepCopy();((ObjectNode)extra.path("commentAssignments").path("comment-3")).put("reason","invented");
        assertThatThrownBy(()->PerspectiveClusterReplay.validate(extra,input,readings,mapper)).isInstanceOf(IllegalArgumentException.class);
    }
}
