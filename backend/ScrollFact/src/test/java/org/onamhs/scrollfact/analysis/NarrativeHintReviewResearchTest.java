package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeHintReviewResearchTest {
    final ObjectMapper m=new ObjectMapper();
    final List<Passage> ps=List.of(new Passage("s","p","Wait two more releases."));
    ObjectNode input(){return m.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","s")),"draft",Map.of("reading-unit-1",Map.of("title","제목","paragraphs",List.of(Map.of("sourceIds",List.of("s"),"text","릴리스를 기다려요.")))),"reviewHints",List.of(Map.of("id","h1","paragraphId","reading-unit-1-paragraph-1","sourceId","s","sourceQuote","two more releases"))));}
    JsonNode output(String status,String quote){return m.valueToTree(Map.of("edits",List.of(),"hintReviews",Map.of("h1",Map.of("status",status,"draftQuote",quote,"reason","검토 이유"))));}
    @Test void unresolvedReceiptIsExplicitAndDoesNotChangeDraft(){var in=input();assertThat(NarrativeEditResearch.apply(output("unresolved",""),in,ps)).isEqualTo(in.path("draft"));}
    @Test void rejectsMissingExtraAndFabricatedEvidence(){
        var in=input();
        for(var out:List.of(m.valueToTree(Map.of("edits",List.of())),output("preserved","두 릴리스"),output("repaired","릴리스를 기다려요."),output("unresolved","없는 문장")))
            assertThatThrownBy(()->NarrativeEditResearch.apply(out,in,ps)).isInstanceOf(ReaderValidationFailure.class);
        var out=(ObjectNode)output("preserved","릴리스를 기다려요.");((ObjectNode)out.path("hintReviews")).set("extra",out.at("/hintReviews/h1"));
        assertThatThrownBy(()->NarrativeEditResearch.apply(out,in,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void repairedEvidenceMustExistAfterAnOwnedEdit(){
        var in=input();var out=(ObjectNode)output("repaired","두 릴리스를 더 기다려요.");
        out.set("edits",m.valueToTree(List.of(Map.of("paragraphId","reading-unit-1-paragraph-1","sourceId","s","sourceQuote","two more releases","issue","수량 누락","oldText","릴리스를 기다려요.","newText","두 릴리스를 더 기다려요."))));
        assertThat(NarrativeEditResearch.apply(out,in,ps).at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("두 릴리스를 더 기다려요.");
        ((ObjectNode)out.at("/hintReviews/h1")).put("draftQuote","없는 교정");
        assertThatThrownBy(()->NarrativeEditResearch.apply(out,in,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsForgedHintsAndSnapshotMutation(){
        var in=input();var bound=(ObjectNode)NarrativeReviewSnapshot.bind(in,ps);
        ((ObjectNode)bound.at("/reviewHints/0")).put("sourceQuote","Wait");
        assertThatThrownBy(()->NarrativeEditResearch.schema(bound,ps)).isInstanceOf(ReaderValidationFailure.class);
        for(var pair:List.of(List.of("sourceId","other"),List.of("sourceQuote","invented"),List.of("paragraphId","other"))){
            var changed=input();((ObjectNode)changed.at("/reviewHints/0")).put(pair.get(0),pair.get(1));
            assertThatThrownBy(()->NarrativeEditResearch.input(changed,ps)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void schemaRequiresEachHintAndLegacyContractUnchanged(){
        var in=input();var schema=m.valueToTree(NarrativeEditResearch.schema(in,ps));
        assertThat(schema.at("/properties/hintReviews/required")).isEqualTo(m.valueToTree(List.of("h1")));
        assertThat(NarrativeEditResearch.input(in,ps)).containsKey("reviewHints");
        in.remove("reviewHints");assertThat(m.valueToTree(NarrativeEditResearch.schema(in,ps)).path("properties").has("hintReviews")).isFalse();
        assertThat(NarrativeEditResearch.apply(m.valueToTree(Map.of("edits",List.of())),in,ps)).isEqualTo(in.path("draft"));
    }
    @Test void exactQuoteDoesNotCertifyMeaning(){
        var in=input(); // This quote is real, but does not preserve the missing quantity. Manual review still required.
        assertThat(NarrativeEditResearch.apply(output("preserved","릴리스를 기다려요."),in,ps)).isEqualTo(in.path("draft"));
    }
}
