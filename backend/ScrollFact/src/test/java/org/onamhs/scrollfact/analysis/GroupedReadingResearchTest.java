package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class GroupedReadingResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#one","첫 원문"),new Passage("section-2","#two","다음 원문"),new Passage("comment-1","#comment","댓글"));
    @Test void keepsExactSourcesInServerAssignedSlotsAndRejectsMissingSlot() {
        var input=mapper.valueToTree(Map.of("document",Map.of("title","글"),"sources",List.of(),"preparedUnits",List.of(Map.of("endSourceId","section-1"),Map.of("endSourceId","section-2"))));
        var data=mapper.valueToTree(GroupedReadingResearch.input(input,passages));
        assertThat(data.at("/units/reading-unit-1/0/text").asText()).isEqualTo("첫 원문");
        assertThat(data.at("/units/reading-unit-2/0/selector").asText()).isEqualTo("#two");
        assertThat(data.path("units").size()).isEqualTo(2);
        var response=mapper.valueToTree(Map.of("reading-unit-1",Map.of("title","첫째","explanation","해설"),"reading-unit-2",Map.of("title","둘째","explanation","다음 해설")));
        assertThat(GroupedReadingResearch.validate(response,input,passages).get(1).sourceIds()).containsExactly("section-2");
        var missing=mapper.valueToTree(Map.of("reading-unit-1",Map.of("title","첫째","explanation","해설")));
        assertThatThrownBy(()->GroupedReadingResearch.validate(missing,input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
