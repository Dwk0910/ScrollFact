package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Source-local reading guidance, never an external truth or intent verdict. */
public final class ContextGuard {
    private ContextGuard() {}
    public record Quote(String sourceId,String quote) {}
    public record Card(String id,String kind,String heading,Quote anchor,List<Quote> related,String explanation,String boundary) {}
    public record Report(String status,List<Card> cards,int rejected) {}
    static final Set<String> KINDS=Set.of("condition","scope","attribution","uncertainty","statistic","contradiction");
    static Report unavailable(){return new Report("not_analyzed",List.of(),0);}
    static Report read(JsonNode nodes,EvaluationInput input) {
        if(nodes==null||nodes.isNull())return unavailable();
        if(!nodes.isArray()||nodes.size()>24)return new Report("partial",List.of(),1);
        var texts=new HashMap<String,String>();
        ReadingNarrative.body(input.passages()).forEach(p->texts.put(p.id(),p.text()));
        texts.put("$title",input.document().title());
        var cards=new ArrayList<Card>();var seen=new HashSet<String>();int rejected=0;
        for(var n:nodes) {
            try {
                String kind=field(n,"kind",30),heading=field(n,"heading",100),explanation=field(n,"explanation",700),boundary=field(n,"boundary",350);
                if(!KINDS.contains(kind))throw new IllegalArgumentException();
                Quote anchor=quote(n.path("anchor"),texts);
                if(!n.path("related").isArray()||n.path("related").isEmpty()||n.path("related").size()>6)throw new IllegalArgumentException();
                var related=new ArrayList<Quote>();var local=new HashSet<Quote>();
                for(var q:n.path("related")) {
                    Quote item=quote(q,texts);
                    if(item.equals(anchor)||!local.add(item))throw new IllegalArgumentException();
                    related.add(item);
                }
                String identity=anchor.toString()+related;
                if(!seen.add(identity))throw new IllegalArgumentException();
                cards.add(new Card("context-"+(cards.size()+1),kind,heading,anchor,List.copyOf(related),explanation,boundary));
            }catch(IllegalArgumentException error){rejected++;}
        }
        return new Report(rejected==0?"completed":"partial",List.copyOf(cards),rejected);
    }
    private static Quote quote(JsonNode n,Map<String,String> texts) {
        String id=field(n,"sourceId",200),text=field(n,"quote",1200);
        if(!texts.containsKey(id)||!texts.get(id).contains(text))throw new IllegalArgumentException();
        return new Quote(id,text);
    }
    private static String field(JsonNode n,String name,int max) {
        var v=n.path(name);if(!v.isTextual()||v.asText().isBlank()||v.asText().length()>max)throw new IllegalArgumentException();return v.asText();
    }
    static Map<String,Object> schema() {
        var string=Map.of("type","string");var quote=object("sourceId",string,"quote",string);
        return Map.of("type","array","items",object("kind",Map.of("type","string","enum",KINDS.stream().sorted().toList()),
            "heading",string,"anchor",quote,"related",Map.of("type","array","items",quote),"explanation",string,"boundary",string));
    }
    private static Map<String,Object> object(Object...fields) {
        var p=new LinkedHashMap<String,Object>();for(int i=0;i<fields.length;i+=2)p.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",p,"required",new ArrayList<>(p.keySet()),"additionalProperties",false);
    }
}
