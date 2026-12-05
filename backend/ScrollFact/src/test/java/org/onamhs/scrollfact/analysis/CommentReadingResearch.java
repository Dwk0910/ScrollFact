package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** Research compatibility wrapper; production uses the same explicit contract. */
final class CommentReadingResearch {
    static final String INSTRUCTIONS=CommentReadingContract.INSTRUCTIONS;
    static JsonNode schema(JsonNode original,EvaluationInput input,ObjectMapper mapper){return CommentReadingContract.schema(original,input,mapper);}
    static JsonNode validateAndRemove(JsonNode output,EvaluationInput input){return CommentReadingContract.validateAndRemove(output,input);}
}
