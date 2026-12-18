package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ConditionRepairReplayTest {
 @Test void evidenceProjectionPreservesIndicesAndQuotesWithoutGeneratedJudgments()throws Exception {
  var json=new ObjectMapper();var input=json.readTree("""
  {"inspections":[{"reason":"generated source verdict"}],"decisions":[
   {"card":{"kind":"condition","anchor":{"sourceId":"a","quote":"original a"},"related":[{"sourceId":"b","quote":"original b"}],"heading":"generated heading","explanation":"generated explanation","boundary":"unsupported guarantee"},"verdict":"supported","relation":"generated link"},
   {"card":{"kind":"scope","anchor":{"sourceId":"c","quote":"original c"},"related":[{"sourceId":"d","quote":"original d"}],"explanation":"another explanation"}}]}
  """);
  var result=ConditionRepairReplay.evidenceOnly(input,json);
  assertEquals(2,result.path("decisions").size());
  for(int i=0;i<2;i++)for(String field:java.util.List.of("kind","anchor","related"))
   assertEquals(input.path("decisions").get(i).path("card").path(field),result.path("decisions").get(i).path("card").path(field));
  assertFalse(result.toString().contains("generated"));assertFalse(result.toString().contains("unsupported"));
  assertTrue(input.toString().contains("unsupported"));
 }
}
