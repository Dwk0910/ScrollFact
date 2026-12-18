package org.onamhs.scrollfact.analysis;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Accept both runtime's unified passages and parser exports with a separate comments array. */
final class ResearchPassages {
    static List<Passage> read(JsonNode data,ObjectMapper mapper) throws Exception {
        var result=new LinkedHashMap<String,Passage>();
        for(String field:List.of("passages","comments")) {
            var rows=data.path(field);
            if(rows.isMissingNode()&&field.equals("comments"))continue;
            if(!rows.isArray())throw new IllegalArgumentException("Expected research "+field+" array");
            var local=new HashSet<String>();
            for(var row:rows) {
                var p=mapper.treeToValue(row,Passage.class);
                if(p.id()==null||p.id().isBlank()||p.text()==null||p.selector()==null||!local.add(p.id())
                    ||(field.equals("comments")&&!p.id().startsWith("comment-")))
                    throw new IllegalArgumentException("Invalid research source in "+field);
                var prior=result.putIfAbsent(p.id(),p);
                if(prior!=null&&!prior.equals(p))throw new IllegalArgumentException("Conflicting research source "+p.id());
            }
        }
        return List.copyOf(result.values());
    }
}
