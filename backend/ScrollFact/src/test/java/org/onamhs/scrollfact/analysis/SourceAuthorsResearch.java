package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Source-provided author IDs only. Missing authors remain unknown; no inference from quoted names. */
final class SourceAuthorsResearch {
    static Map<String,String> input(JsonNode data,List<Passage> passages) {
        var result=new LinkedHashMap<String,String>();var known=new HashSet<String>();
        passages.forEach(p->known.add(p.id()));var authors=data.path("sourceAuthors");
        if(authors.isMissingNode())return result;
        if(!authors.isObject())throw invalid();
        var fields=authors.fields();
        while(fields.hasNext()) {
            var field=fields.next();
            if(!known.contains(field.getKey())||!field.getValue().isTextual())throw invalid();
            if(!field.getValue().asText().isBlank())result.put(field.getKey(),field.getValue().asText());
        }
        return Collections.unmodifiableMap(result);
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/sourceAuthors");}
}
