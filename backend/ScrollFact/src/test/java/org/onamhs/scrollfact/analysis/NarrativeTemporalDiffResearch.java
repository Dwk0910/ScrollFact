package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Local edit audit only: literal changes are not a semantic error or truth judgment. */
final class NarrativeTemporalDiffResearch {
    static JsonNode report(JsonNode before,JsonNode after,ObjectMapper mapper) {
        if(!before.isObject()||!after.isObject()||before.size()!=after.size())throw invalid();
        var result=mapper.createObjectNode().put("schemaVersion",1)
            .put("assessment","literal_changes_not_semantic_verdict");
        var changes=result.putArray("paragraphChanges");int checked=0;
        for(var fields=before.fields();fields.hasNext();) {
            var field=fields.next();String unit=field.getKey();
            var oldRows=field.getValue().path("paragraphs");var newRows=after.path(unit).path("paragraphs");
            if(!oldRows.isArray()||!newRows.isArray()||oldRows.size()!=newRows.size())throw invalid();
            for(int i=0;i<oldRows.size();i++) {
                var old=oldRows.get(i);var next=newRows.get(i);checked++;
                if(!old.path("text").isTextual()||!next.path("text").isTextual()
                    ||!old.path("sourceIds").isArray()||!old.path("sourceIds").equals(next.path("sourceIds")))throw invalid();
                var removed=literals(old.path("text").asText());var added=literals(next.path("text").asText());
                var common=new HashSet<>(removed);common.retainAll(added);removed.removeAll(common);added.removeAll(common);
                if(removed.isEmpty()&&added.isEmpty())continue;
                var row=changes.addObject().put("paragraphId",unit+"-paragraph-"+(i+1));
                row.set("sourceIds",old.path("sourceIds").deepCopy());
                row.set("removed",mapper.valueToTree(removed));row.set("added",mapper.valueToTree(added));
            }
        }
        return result.put("paragraphsChecked",checked).put("changedParagraphCount",changes.size());
    }
    private static Set<String> literals(String text) {
        var values=new LinkedHashSet<String>();
        GeminiTemporalContract.literals(text).forEach(s->values.add(s.replaceAll("\\s+","")));
        return values;
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Temporal edit audit requires unchanged paragraph/source alignment");}
}
