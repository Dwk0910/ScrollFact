package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardInlineDefinitionsTest {
    final ObjectMapper mapper=new ObjectMapper();
    EvaluationInput input(String html) {
        var page=new HtmlParser().parseOriginal("<article>"+html+"</article>","https://example.org/guide");
        return new EvaluationInput(new DocumentInfo("https://example.org/guide","Guide"),page.passages(),List.of(),List.of(),p->{},page.context());
    }
    ObjectNode data(String a,String b) {
        var data=mapper.createObjectNode().put("inlinePairSources",true).put("groundedPairEvidence",true);
        data.putArray("relationPairs").addObject().put("id","pair-1").put("a",a).put("b",b);
        return data;
    }
    ObjectNode body(JsonNode request)throws Exception{return (ObjectNode)mapper.readTree(request.at("/contents/0/parts/0/text").asText());}
    EvaluationInput replaceDefinitions(EvaluationInput original,List<SourceDefinitionList> definitions)throws Exception {
        var context=(ObjectNode)mapper.valueToTree(original.context());context.set("definitionLists",mapper.valueToTree(definitions));
        return new EvaluationInput(original.document(),original.passages(),List.of(),List.of(),p->{},mapper.treeToValue(context,DocumentContext.class));
    }

    @Test void optInRepeatsOnlyTheActualEntryBesideThePairAndPreservesAllOtherInputs()throws Exception {
        var input=input("<h2>Unpack</h2><p>Unpack stored files.</p><dl><dt>Disable AutoPack, keep packed files</dt>"
            +"<dd>Only deactivates future packing.</dd><dt>Write files</dt><dd>Overwrites existing files.</dd></dl>");
        var data=data("section-1","section-3");
        data.set("document",mapper.valueToTree(input.document()));data.set("context",mapper.valueToTree(input.context()));
        data.putArray("sources");data.putArray("comments");
        var baseline=ContextGuardPairProbe.request(data,input,mapper);
        data.put("inlineDefinitionContext",false);
        assertEquals(baseline,ContextGuardPairProbe.request(data,input,mapper));
        data.put("inlineDefinitionContext",true);
        ((ObjectNode)data.at("/relationPairs/0")).put("bDefinitionContext","FORGED_CONTEXT").put("expected","PRIVATE_VERDICT");
        var beforeInput=mapper.valueToTree(input);var beforeData=data.deepCopy();
        var request=ContextGuardPairProbe.request(data,input,mapper);var expanded=body(request);
        assertEquals(0,expanded.at("/pairs/0/aDefinitionContext").size());
        assertEquals(1,expanded.at("/pairs/0/bDefinitionContext").size());
        assertEquals("description",expanded.at("/pairs/0/bDefinitionContext/0/memberRole").asText());
        assertEquals("section-2",expanded.at("/pairs/0/bDefinitionContext/0/terms/0/sourceId").asText());
        assertEquals("Disable AutoPack, keep packed files",expanded.at("/pairs/0/bDefinitionContext/0/terms/0/text").asText());
        assertEquals("Only deactivates future packing.",expanded.at("/pairs/0/bDefinitionContext/0/descriptions/0/text").asText());
        var group=expanded.at("/pairs/0/bDefinitionContext").toString();
        assertFalse(group.contains("Write files"));assertFalse(group.contains("Overwrites"));
        assertFalse(request.toString().contains("FORGED_CONTEXT"));assertFalse(request.toString().contains("PRIVATE_VERDICT"));
        for(var pair:expanded.path("pairs"))((ObjectNode)pair).remove(List.of("aDefinitionContext","bDefinitionContext"));
        assertEquals(body(baseline),expanded);
        assertEquals(baseline.path("systemInstruction"),request.path("systemInstruction"));
        assertEquals(baseline.path("generationConfig"),request.path("generationConfig"));
        FailureLessonsTest.assertAllLessons(request.at("/systemInstruction/parts/0/text").asText());
        GroqResearchReplay.validateCaptured("context-pair-probe",data,request,input.passages(),mapper);
        assertEquals(beforeInput,mapper.valueToTree(input));assertEquals(beforeData,data);
        assertEquals(request,ContextGuardPairProbe.request(data,input,mapper));
    }

    @Test void identicalDescriptionsStayWithTheirOwnTermsAndTermSideKeepsItsDirection()throws Exception {
        var input=input("<dl><dt>Current directory</dt><dd>Overwrite if present.</dd>"
            +"<dt>Original location</dt><dd>Overwrite if present.</dd></dl>");
        var data=data("section-1","section-4").put("inlineDefinitionContext",true);
        var pair=body(ContextGuardPairProbe.request(data,input,mapper)).at("/pairs/0");
        assertEquals("section-1",pair.path("a").asText());assertEquals("section-4",pair.path("b").asText());
        assertEquals("term",pair.at("/aDefinitionContext/0/memberRole").asText());
        assertEquals("section-2",pair.at("/aDefinitionContext/0/descriptions/0/sourceId").asText());
        assertEquals("section-3",pair.at("/bDefinitionContext/0/terms/0/sourceId").asText());
        assertEquals("Original location",pair.at("/bDefinitionContext/0/terms/0/text").asText());
        assertEquals(1,pair.at("/bDefinitionContext/0/entryIndex").asInt());
    }

    @Test void multipleTermsAndSplitDescriptionsRetainTheWholeAuthoredGroupOnce()throws Exception {
        var input=input("<dl><dt>Term</dt><dt>Alias</dt><dd><p>First detail.</p><p>Second detail.</p></dd>"
            +"<dd>Alternative detail.</dd></dl>");
        var data=data("section-2","section-4").put("inlineDefinitionContext",true);
        var pair=body(ContextGuardPairProbe.request(data,input,mapper)).at("/pairs/0");
        assertEquals(1,pair.path("aDefinitionContext").size());assertEquals(1,pair.path("bDefinitionContext").size());
        assertEquals(2,pair.at("/bDefinitionContext/0/terms").size());
        assertEquals(3,pair.at("/bDefinitionContext/0/descriptions").size());
        assertEquals("section-3",pair.at("/bDefinitionContext/0/descriptions/0/sourceId").asText());
        assertEquals("section-4",pair.at("/bDefinitionContext/0/descriptions/1/sourceId").asText());
        assertEquals("section-5",pair.at("/bDefinitionContext/0/descriptions/2/sourceId").asText());
    }

    @Test void nestedDefinitionsDoNotImportAnOuterOrSiblingTerm()throws Exception {
        var input=input("<dl><dt>Outer</dt><dd><p>Outer before.</p><dl><dt>Inner</dt><dd>Inner limit.</dd></dl>"
            +"<p>Outer after.</p></dd></dl>");
        var data=data("section-2","section-4").put("inlineDefinitionContext",true);
        var pair=body(ContextGuardPairProbe.request(data,input,mapper)).at("/pairs/0");
        assertEquals("Outer",pair.at("/aDefinitionContext/0/terms/0/text").asText());
        assertEquals(2,pair.at("/aDefinitionContext/0/descriptions").size());
        assertEquals("Inner",pair.at("/bDefinitionContext/0/terms/0/text").asText());
        assertEquals(1,pair.at("/bDefinitionContext/0/descriptions").size());
        assertFalse(pair.path("bDefinitionContext").toString().contains("Outer"));
    }

    @Test void ordinaryHeadingsAndNeighborsDoNotBecomeInventedDefinitions()throws Exception {
        var input=input("<h2>Options</h2><p>First claim.</p><p>Nearby explanation.</p>");
        var data=data("section-1","section-2").put("inlineDefinitionContext",true);
        var pair=body(ContextGuardPairProbe.request(data,input,mapper)).at("/pairs/0");
        assertTrue(pair.path("aDefinitionContext").isEmpty());assertTrue(pair.path("bDefinitionContext").isEmpty());
        assertEquals("Nearby explanation.",pair.path("bText").asText());
    }

    @Test void malformedUnknownOrRepeatedMembershipFailsRatherThanShrinkingAnEntry()throws Exception {
        var original=input("<dl><dt>Term</dt><dd>Description.</dd></dl>");
        var data=data("section-1","section-2").put("inlineDefinitionContext",true);
        for(var entry:List.of(new SourceDefinition(List.of("unknown"),List.of("section-2")),
            new SourceDefinition(List.of("section-1","section-1"),List.of("section-2")),
            new SourceDefinition(List.of("section-1"),List.of("section-1")),
            new SourceDefinition(List.of(),List.of("section-2")))) {
            var bad=replaceDefinitions(original,List.of(new SourceDefinitionList("dl",List.of(entry))));
            assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.request(data,bad,mapper));
        }
        var entry=new SourceDefinition(List.of("section-1"),List.of("section-2"));
        var repeated=replaceDefinitions(original,List.of(new SourceDefinitionList("dl",List.of(entry,entry))));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.request(data,repeated,mapper));
        data.put("inlineDefinitionContext","true");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.request(data,original,mapper));
    }

    @Test void addingDefinitionContextNeverMakesACombinedTermAndDescriptionAValidQuote()throws Exception {
        var input=input("<p>Files can be unpacked.</p><dl><dt>Remove Pack</dt><dd>Does not write files.</dd></dl>");
        var data=data("section-1","section-3").put("inlineDefinitionContext",true);
        var output=mapper.createObjectNode();output.putArray("decisions").addObject().put("id","pair-1")
            .put("aQuote","Files can be unpacked.").put("aMeaning","개별 파일 해제 안내")
            .put("bQuote","Remove Pack Does not write files.").put("bEffect","이 선택지는 파일을 쓰지 않음")
            .put("verdict","requires_condition").put("reason","선택지의 동작을 구분함");
        var report=ContextGuardPairProbe.validate(output,data,input,mapper);
        assertEquals("pair-1",report.at("/unresolvedPairIds/0").asText());
        assertFalse(report.path("rejectedEvidence").isEmpty());
    }
}
