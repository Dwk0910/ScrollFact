package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeEditSpansTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode fixture()throws Exception {try(var stream=getClass().getResourceAsStream("/narrative-literal/b485-hint-references.json")){return m.readTree(stream);}}
    List<Passage> passages(JsonNode in){var result=new ArrayList<Passage>();for(var p:in.path("passages"))result.add(new Passage(p.path("id").asText(),p.path("selector").asText(),p.path("text").asText()));return result;}
    JsonNode wire(JsonNode fixture,List<Passage> ps){
        var result=fixture.path("wire").deepCopy();var targets=NarrativeEditTargets.targets(fixture.path("input"),ps);
        for(var edit:result.path("edits")) {
            var node=(ObjectNode)edit;node.remove("newText");var rows=node.putArray("replacements");
            for(var token:NarrativeEditSpans.tokens(targets.get(edit.path("targetId").asText()).text())) {
                String replacement=switch(token.text()){case "섭씨"->"화씨";case "2,600도까지","1,800도까지"->"화씨 "+token.text();default->null;};
                if(replacement!=null)rows.addObject().put("startToken",token.index()).put("endToken",token.index()).put("text",replacement);
            }
        }return result;
    }
    JsonNode apply(JsonNode out,JsonNode in,List<Passage> ps){return NarrativeEditResearch.apply(NarrativeEditTargets.restore(NarrativeHintReferences.restore(NarrativeEditSpans.restore(out,in,ps),in,ps),in,ps),in,ps);}
    @Test void actualDraftChangesOnlyThreeTemperatureSpans()throws Exception {
        var f=fixture();var in=f.path("input");var ps=passages(in);var wire=wire(f,ps);var before=wire.deepCopy();
        assertThat(apply(wire,in,ps)).isEqualTo(f.path("expected"));assertThat(wire).isEqualTo(before);
        assertThat(apply(wire,in,ps).at("/reading-unit-3/paragraphs/0/text").asText()).contains("철을 녹일 수 있는");
        assertThat(NarrativeEditSpans.schema(in,ps,m).at("/properties/edits/items/properties").has("newText")).isFalse();
    }
    @Test void rejectsReversedOutOfRangeFractionalOverlappingAndExtraFields()throws Exception {
        var f=fixture();var in=f.path("input");var ps=passages(in);
        for(String mode:List.of("reverse","outside","fractional","overlap","extra")) {
            var out=wire(f,ps);var row=(ObjectNode)out.at("/edits/0/replacements/0");
            switch(mode) {
                case "reverse"->row.put("endToken",-1);
                case "outside"->row.put("endToken",99999);
                case "fractional"->row.put("startToken",1.5);
                case "extra"->row.put("oldText","fake");
                case "overlap"->((com.fasterxml.jackson.databind.node.ArrayNode)out.at("/edits/0/replacements")).add(row.deepCopy());
            }
            assertThatThrownBy(()->apply(out,in,ps)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void offsetsRetainUnicodeAndWhitespace(){
        String text="🛰️  설명\t화씨\u00a01800도예요.";var tokens=NarrativeEditSpans.tokens(text);
        assertThat(tokens.stream().map(NarrativeEditSpans.Token::text).toList()).containsExactly("🛰️","설명","화씨","1800도예요.");
        for(var t:tokens)assertThat(text.substring(t.start(),t.end())).isEqualTo(t.text());
    }
    @Test void stillRejectsFabricatedEvidenceAndDoesNotValidateMeaning()throws Exception {
        var f=fixture();var in=f.path("input");var ps=passages(in);var out=wire(f,ps);
        ((ObjectNode)out.at("/edits/0")).put("sourceQuote","fabricated");
        assertThatThrownBy(()->apply(out,in,ps)).isInstanceOf(ReaderValidationFailure.class);
        var wrong=wire(f,ps);((ObjectNode)wrong.at("/edits/0/replacements/0")).put("text","잘못된 단위");
        assertThat(apply(wrong,in,ps).at("/reading-unit-3/paragraphs/0/text").asText()).contains("잘못된 단위");
    }
    @Test void groqReplayUsesExactSpanInputAndExistingValidators()throws Exception {
        var f=fixture();var in=f.path("input");var ps=passages(in);var request=m.createObjectNode();
        request.putArray("contents").addObject().putArray("parts").addObject().put("text",m.writeValueAsString(NarrativeEditSpans.input(in,ps)));
        request.putObject("generationConfig").set("responseJsonSchema",NarrativeEditSpans.schema(in,ps,m));
        GroqResearchReplay.validateCaptured("narrative-span-references",in,request,ps,m);
        assertThat(GroqResearchReplay.validateOutput("narrative-span-references",wire(f,ps),in,ps,m)).isEqualTo(f.path("expected"));
        ((ObjectNode)request.at("/contents/0/parts/0")).put("text",m.writeValueAsString(NarrativeEditTargets.input(in,ps)));
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-span-references",in,request,ps,m)).hasMessageContaining("input differs");
    }

    @Test void compactTokenTablePreservesEveryTokenAndAllSourceContext()throws Exception {
        var f=fixture();var in=(ObjectNode)f.path("input");var ps=passages(in);
        JsonNode full=m.valueToTree(NarrativeEditSpans.input(in,ps));
        in.put("compactEditTokenTable",true);JsonNode compact=m.valueToTree(NarrativeEditSpans.input(in,ps));
        for(var fields=full.path("editTokenIndices").fields();fields.hasNext();) {
            var entry=fields.next();var tokens=compact.path("editTokenIndices").path(entry.getKey());
            assertThat(tokens.size()).isEqualTo(entry.getValue().size());
            for(int i=0;i<tokens.size();i++)assertThat(tokens.get(i)).isEqualTo(entry.getValue().get(i).path("text"));
        }
        ((ObjectNode)full).remove("editTokenIndices");((ObjectNode)compact).remove("editTokenIndices");
        assertThat(compact).isEqualTo(full);
        assertThat(apply(wire(f,ps),in,ps)).isEqualTo(f.path("expected"));
    }

    @Test void preparesTemporalRepairWithoutBorrowingAnotherUnitsEvidence()throws Exception {
        JsonNode in;String prompt;
        try(var stream=getClass().getResourceAsStream("/narrative-literal/b518-repair-case.json")){in=m.readTree(stream);}
        try(var stream=getClass().getResourceAsStream("/narrative-literal/span-repair-prompt.ko.txt")){prompt=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
        var ps=passages(in);var data=m.valueToTree(NarrativeEditSpans.input(in,ps));
        var request=m.createObjectNode();request.putObject("systemInstruction").putArray("parts").addObject().put("text",prompt);
        request.putArray("contents").addObject().put("role","user").putArray("parts").addObject().put("text",m.writeValueAsString(data));
        var config=request.putObject("generationConfig");config.put("responseMimeType","application/json").put("candidateCount",1).put("maxOutputTokens",6000);
        config.set("responseJsonSchema",NarrativeEditSpans.schema(in,ps,m));
        GroqResearchReplay.validateCaptured("narrative-span-references",in,request,ps,m);
        var before=in.deepCopy();var wrong=in.deepCopy();
        ((ObjectNode)wrong.at("/reviewHints/0")).put("sourceId","section-14").put("sourceQuote",ps.get(13).text());
        assertThatThrownBy(()->NarrativeEditSpans.input(wrong,ps)).isInstanceOf(RuntimeException.class);
        assertThat(in).isEqualTo(before);
        String path=System.getenv("SCROLLFACT_SPAN_REQUEST_OUTPUT");
        if(path!=null)java.nio.file.Files.writeString(java.nio.file.Path.of(path),m.writerWithDefaultPrettyPrinter().writeValueAsString(request));
    }

}
