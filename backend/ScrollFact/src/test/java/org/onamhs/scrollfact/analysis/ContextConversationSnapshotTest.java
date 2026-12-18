package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextConversationSnapshotTest {
 final ObjectMapper json=new ObjectMapper();
 final ContextGuardConversationConnectionsTest fixture=new ContextGuardConversationConnectionsTest();
 @Test void collectionKeepsItsSnapshotWhenConvertedToGraphInput()throws Exception {
  var report=ContextGuardConditionInventory.validate(fixture.data().path("conditionInventory"),fixture.input,fixture.scope,json);
  var data=ContextGuardConditionReview.data(report,json);
  assertEquals("conversation-v1",data.path("contextScope").asText());
  assertEquals(report.path("inputFingerprint"),data.path("conditionInventoryFingerprint"));
  assertFalse(data.has("sourceRegistry"));
  assertDoesNotThrow(()->ContextGuardConnectionGraph.request(data,fixture.input,fixture.scope,json));
  data.remove("conditionInventoryFingerprint");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.request(data,fixture.input,fixture.scope,json));
 }
 @Test void identicalTextWithDifferentReplyOwnerOrQuotationContextCannotReuseInventory() {
  var original=fixture.input;var old=fixture.data();
  var authors=new HashMap<>(original.context().sourceAuthors());authors.put("comment-1","Different owner");
  for(var context:List.of(new DocumentContext("",Map.of(),List.of(),original.context().quotations(),authors),
      new DocumentContext("",Map.of(),List.of(),List.of(),original.context().sourceAuthors()))) {
   var changed=new EvaluationInput(original.document(),original.passages(),List.of(),List.of(),null,context);
   var scope=ContextGuardSourceScope.conversation(changed);
   var error=assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.inventory(old,changed,scope,json));
   assertEquals("inventory_input_mismatch",error.location);
   assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.validate(fixture.graph(),old,changed,scope,json));
  }
 }
 @Test void changedDocumentOrReplyCannotBorrowAValidOldCollection() {
  var original=fixture.input;var passages=new ArrayList<>(original.passages());
  var reply=passages.get(2);passages.set(2,new Passage(reply.id(),reply.selector(),reply.text()+" This applies only to public folders."));
  for(var changed:List.of(new EvaluationInput(new DocumentInfo("https://example.org/another",original.document().title()),original.passages(),List.of(),List.of(),null,original.context()),
      new EvaluationInput(original.document(),passages,List.of(),List.of(),null,original.context())))
   assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.inventory(fixture.data(),changed,ContextGuardSourceScope.conversation(changed),json));
 }
}
