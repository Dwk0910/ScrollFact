package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ProviderFailureSchemaTest {
 private ApiFailure failure(int http,String message)throws Exception {
  return ProviderFailure.response("Gemini","test",http,new ObjectMapper().writeValueAsBytes(Map.of("error",Map.of("status","INVALID_ARGUMENT","message",message))));
 }
 @Test void classifiesComplexityWithoutExposingUpstreamText()throws Exception {
  for(String phrase:new String[]{"response schema has too many states for serving", "schema is too complex", "schema complexity limit exceeded"}) {
   var error=failure(400,phrase+" private-key-and-document");
   assertThat(error.code).isEqualTo("provider_schema_complexity");
   assertThat(JobFailure.from(error).action()).isEqualTo("contact_support");
   assertThat(error.getMessage()).doesNotContain("private-key-and-document").doesNotContain(phrase);
  }
 }
 @Test void separatesInvalidSchemaFromOtherBadRequests()throws Exception {
  assertThat(failure(400,"response_schema unsupported keyword private").code).isEqualTo("provider_schema_invalid");
  assertThat(failure(400,"API key invalid").code).isEqualTo("provider_failed");
  assertThat(failure(400,"too many states in source text").code).isEqualTo("provider_failed");
  assertThat(failure(503,"schema too complex").code).isEqualTo("provider_failed");
 }
}
