package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardAnchorReviewTest {
    final ContextGraphAnchorReviewReplayTest f=new ContextGraphAnchorReviewReplayTest();
    final ObjectMapper json=f.json;

    @Test void promotedCoreMatchesReplayRequestAndResultForBothHistoricalPromptModes()throws Exception {
        for(boolean fidelity:List.of(false,true)) {
            var data=f.data("claim","other");data.put("presentationFidelity",fidelity);
            data.putArray("selectedAnchorSourceIds").add("claim");
            var saved=ContextGuardAnchorReview.bind(data,f.input,json);
            var request=ContextGuardAnchorReview.request(data,f.input,json,saved);
            assertEquals(ContextGraphAnchorReviewReplay.request(data,f.input,json),request);
            FailureLessons.verifyPayload(json.writeValueAsBytes(request));
            var output=f.output(f.row("claim","applicable",0));
            assertEquals(ContextGraphAnchorReviewReplay.result(data,output,f.input,json),ContextGuardAnchorReview.result(data,output,f.input,json,saved));
        }
    }

    @Test void productionStateNeedsActualCurrentInventoryAndGraphRatherThanFabricatedCapturedRequest()throws Exception {
        var data=f.data("claim");var raw=data.deepCopy();
        data.remove(List.of("connectionGraphRequest","wholeParagraphAnchor"));
        var state=ContextGuardAnchorReview.bind(data,f.input,json);
        assertEquals(ContextGraphAnchorReviewReplay.request(raw,f.input,json),ContextGuardAnchorReview.request(data,f.input,json,state));
        assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.request(data,f.input,json));
        var invalid=(ObjectNode)data.deepCopy();((ObjectNode)invalid.at("/conditionInventory/inspections/2/items/0")).put("quote","Invented condition");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardAnchorReview.bind(invalid,f.input,json));
    }

    @Test void boundStateCannotBeReusedForAnotherOriginalEvenWhenOldQuotesRemainSubstrings()throws Exception {
        var data=f.data("claim");var state=ContextGuardAnchorReview.bind(data,f.input,json);
        var passages=new ArrayList<>(f.input.passages());var first=passages.get(0);
        passages.set(0,new Passage(first.id(),first.selector(),first.text()+" This claim applies only to staff."));
        var other=new EvaluationInput(f.input.document(),passages,List.of());
        assertThrows(ReaderValidationFailure.class,()->ContextGuardAnchorReview.request(data,other,json,state));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardAnchorReview.result(data,f.output(f.row("claim","applicable",0)),other,json,state));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardAnchorReview.merge(data,List.of(),List.of(),other,json,state));
    }

    @Test void stateCopiesPreventDiagnosticOrInputMutationsFromChangingAcceptedQuotations()throws Exception {
        var data=f.data("claim");var state=ContextGuardAnchorReview.bind(data,f.input,json);
        ((ObjectNode)state.graph()).removeAll();((ObjectNode)state.inventory()).removeAll();
        ((ObjectNode)data.path("connectionGraphOutput")).removeAll();
        var result=ContextGuardAnchorReview.result(data,f.output(f.row("claim","applicable",0)),f.input,json,state);
        assertEquals(1,result.path("cards").size());
        assertEquals(f.input.passages().get(2).text(),result.at("/cards/0/related/0/quote").asText());
    }

    @Test void focusedModeIsAppliedInSharedRequestAndOutputPathWithoutWeakeningReceipts()throws Exception {
        var data=f.data("claim");data.put("focusedPresentation",true);
        var state=ContextGuardAnchorReview.bind(data,f.input,json);
        var request=ContextGuardAnchorReview.request(data,f.input,json,state);
        var fields=request.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card/properties");
        assertFalse(fields.has("heading"));assertFalse(fields.has("boundary"));
        FailureLessons.verifyPayload(json.writeValueAsBytes(request));
        var row=f.row("claim","applicable",0);((ObjectNode)row.path("card")).remove(List.of("heading","boundary"));
        var output=f.output(row);
        var result=ContextGuardAnchorReview.result(data,output,f.input,json,state);
        assertEquals(1,result.path("cards").size());
        assertEquals("관련 조건",result.at("/cards/0/heading").asText());
        assertEquals(ContextCardPresentation.SOURCE_READING_GUIDANCE,result.at("/cards/0/boundary").asText());
        assertFalse(output.at("/rows/0/card").has("heading"));
        ((ObjectNode)row.path("comparisons").get(0)).put("verdict","not_applicable");
        assertEquals(0,ContextGuardAnchorReview.result(data,f.output(row),f.input,json,state).path("cards").size());
    }
}
