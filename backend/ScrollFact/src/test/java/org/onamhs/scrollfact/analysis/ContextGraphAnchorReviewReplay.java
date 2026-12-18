package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Replay keeps captured-request integrity checks; the actual contract/validator are production code. */
final class ContextGraphAnchorReviewReplay {
 static final String PROMPT=ContextGuardAnchorReview.PROMPT;
 static final String PRESENTATION_MARKER=ContextGuardAnchorReview.PRESENTATION_MARKER;
 static final String ORIGINAL_WRITING_INSTRUCTIONS=ContextGuardAnchorReview.ORIGINAL_WRITING_INSTRUCTIONS;
 static final String FIDELITY_WRITING_INSTRUCTIONS=ContextGuardAnchorReview.FIDELITY_WRITING_INSTRUCTIONS;
 static String presentationLessons(ObjectMapper mapper)throws IOException {return ContextGuardAnchorReview.presentationLessons(mapper);}
 static String presentationLessons(InputStream stream,ObjectMapper mapper)throws IOException {return ContextGuardAnchorReview.presentationLessons(stream,mapper);}
 private static ContextGuardAnchorReview.State saved(JsonNode data,EvaluationInput input,ObjectMapper mapper)throws Exception {
  ContextGraphReviewReplay.saved(data,input,mapper);
  return ContextGuardAnchorReview.bind(data,input,mapper);
 }
 static JsonNode request(JsonNode data,EvaluationInput input,ObjectMapper mapper)throws Exception {
  return ContextGuardAnchorReview.request(data,input,mapper,saved(data,input,mapper));
 }
 static List<JsonNode> batches(JsonNode data,EvaluationInput input,int size,ObjectMapper mapper)throws Exception {
  return ContextGuardAnchorReview.batches(data,input,size,mapper,saved(data,input,mapper));
 }
 static JsonNode result(JsonNode data,JsonNode output,EvaluationInput input,ObjectMapper mapper)throws Exception {
  return ContextGuardAnchorReview.result(data,output,input,mapper,saved(data,input,mapper));
 }
 static JsonNode merge(JsonNode data,List<JsonNode> batches,List<JsonNode> outputs,EvaluationInput input,ObjectMapper mapper)throws Exception {
  return ContextGuardAnchorReview.merge(data,batches,outputs,input,mapper,saved(data,input,mapper));
 }
}
