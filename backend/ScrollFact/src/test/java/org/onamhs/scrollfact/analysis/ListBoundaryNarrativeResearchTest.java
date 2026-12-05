package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ListBoundaryNarrativeResearchTest {
    @Test void localReferenceGrammarExcludesContextAndRetainsListBoundaryPolicy() throws Exception {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","글"),
            List.of(new Passage("s10","#a","조건"),new Passage("s11","#b","항목"),new Passage("comment-1","#c","댓글")),
            List.of(),List.of(),p -> {},new DocumentContext("",Map.of(),List.of(new SourceList("list","ul",List.of("s11"),"s10"))));
        var base=ListBoundaryNarrativeResearch.schema(input,mapper,false);
        var strict=ListBoundaryNarrativeResearch.localReferenceSchema(input,mapper,true);
        var soft=ListBoundaryNarrativeResearch.localReferenceSchema(input,mapper,false);
        String root="/properties/readingUnits/items/properties";
        assertThat(strict.at(root+"/endSourceId/enum")).isEqualTo(mapper.readTree("[\"s11\"]"));
        assertThat(soft.at(root+"/endSourceId/enum")).isEqualTo(mapper.readTree("[\"s10\",\"s11\"]"));
        assertThat(strict.at(root+"/paragraphs/items/properties/sourceIds/items/enum")).isEqualTo(mapper.readTree("[\"s10\",\"s11\"]"));
        assertThat(base.at(root+"/endSourceId/enum").isMissingNode()).isTrue();
        var outside=mapper.readTree("{\"readingUnits\":[{\"endSourceId\":\"s12\",\"title\":\"外\",\"paragraphs\":[{\"sourceIds\":[\"s12\"],\"text\":\"참고용 문단\"}]}]}");
        assertThatThrownBy(()->ListBoundaryNarrativeResearch.validate(outside,input,mapper,false)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void protectsAdjacentIntroAndEntireListWithoutChangingOriginalIds() {
        var passages=java.util.stream.IntStream.rangeClosed(1,7).mapToObj(i -> new Passage("s"+i,"#p"+i,"본문"+i)).toList();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","글"),passages,List.of(),List.of(),p -> {},
            new DocumentContext("",Map.of(),List.of(new SourceList("first","ul",List.of("s2","s3"),""),
                new SourceList("second","ul",List.of("s5","s6"),"s4"))));
        assertThat(ListBoundaryNarrativeResearch.allowedEnds(input)).containsExactly("s1","s3","s6","s7");
        var remote = new EvaluationInput(input.document(),passages,List.of(),List.of(),p -> {},
            new DocumentContext("",Map.of(),List.of(new SourceList("x","ul",List.of("s5","s6"),"s1"))));
        assertThat(ListBoundaryNarrativeResearch.allowedEnds(remote)).containsExactly("s1","s2","s3","s4","s6","s7");
    }
    @Test void refusesSplitIntroEvenWhenEveryOriginalIdIsCovered() throws Exception {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","글"),List.of(new Passage("s1","#a","다음은 조건"),new Passage("s2","#b","목록 항목")),List.of(),List.of(),p -> {},
            new DocumentContext("",Map.of(),List.of(new SourceList("list","ul",List.of("s2"),"s1"))));
        var output=mapper.readTree("{\"readingUnits\":[{\"endSourceId\":\"s1\",\"title\":\"제목\",\"paragraphs\":[{\"sourceIds\":[\"s1\"],\"text\":\"조건\"}]},{\"endSourceId\":\"s2\",\"title\":\"목록\",\"paragraphs\":[{\"sourceIds\":[\"s2\"],\"text\":\"항목\"}]}]}");
        assertThatThrownBy(() -> ListBoundaryNarrativeResearch.validate(output,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
}
