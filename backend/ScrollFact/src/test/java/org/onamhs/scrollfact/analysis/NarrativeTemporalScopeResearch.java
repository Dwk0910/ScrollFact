package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Surface provenance hints only; matching a date never validates its event role. */
final class NarrativeTemporalScopeResearch {
    record Hint(String unitId,int paragraphIndex,String literal,List<String> linkedSourceIds,
                List<String> otherSourceIds,String kind) {}
    private static String spaces(String s) {
        var b=new StringBuilder();
        s.codePoints().forEach(c->b.appendCodePoint(Character.isWhitespace(c)||Character.isSpaceChar(c)?' ':c));
        return b.toString();
    }
    private static String key(String s) { return spaces(s).replaceAll("\\s+","").replaceFirst("(?:부터|까지|이내|이후|이전|경|쯤)$",""); }
    private static Set<String> literals(String text) {
        var set=new LinkedHashSet<String>();
        GeminiTemporalContract.literals(spaces(text)).forEach(t->set.add(key(t)));
        return set;
    }
    static List<Hint> audit(List<ReadingNarrative.Unit> units,List<Passage> passages) {
        var source=new LinkedHashMap<String,Set<String>>();
        for(var p:ReadingNarrative.body(passages))
            if(source.putIfAbsent(p.id(),literals(p.text()))!=null)throw new IllegalArgumentException("Duplicate source");
        var result=new ArrayList<Hint>();var ids=new HashSet<String>();
        for(var u:units) {
            if(!ids.add(u.id())||u.sourceIds().isEmpty()||!source.keySet().containsAll(u.sourceIds())||new HashSet<>(u.sourceIds()).size()!=u.sourceIds().size())throw new IllegalArgumentException("Invalid unit");
            for(int i=0;i<u.paragraphs().size();i++) {
                var p=u.paragraphs().get(i);var refs=p.sourceIds();
                if(refs.isEmpty()||new HashSet<>(refs).size()!=refs.size()||!u.sourceIds().containsAll(refs))throw new IllegalArgumentException("Invalid paragraph references");
                var supported=new HashSet<String>();refs.forEach(id->supported.addAll(source.get(id)));
                for(String value:GeminiTemporalContract.literals(spaces(p.text()))) {
                    String k=key(value);if(supported.contains(k))continue;
                    var elsewhere=source.entrySet().stream().filter(e->!refs.contains(e.getKey())&&e.getValue().contains(k)).map(Map.Entry::getKey).toList();
                    result.add(new Hint(u.id(),i,value,List.copyOf(refs),elsewhere,elsewhere.isEmpty()?"surface_not_found_requires_review":"surface_only_outside_linked_sources"));
                }
            }
        }
        return List.copyOf(result);
    }
}
