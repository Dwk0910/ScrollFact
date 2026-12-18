package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import java.util.*;
import org.jsoup.nodes.*;

/** Preserves authored definition groups without altering or combining source passages. */
final class DefinitionListContext {
    private DefinitionListContext() {}

    static List<SourceDefinitionList> extract(Document document,List<Passage> body,List<Passage> comments) {
        var owners=new IdentityHashMap<Element,List<String>>();
        var passages=new ArrayList<>(body);passages.addAll(comments);
        for(var passage:passages) {
            String selector=passage.selector().replaceFirst("::sf-paragraph\\(\\d+\\)$","");
            var matches=document.select(selector);
            if(matches.size()!=1)continue;
            var element=matches.first();
            if(CommentExtractor.hidden(element))continue;
            var owner=element.closest("dt,dd");
            // A nested dl owns its own passages. Do not import them into an outer dd.
            if(owner==null||owner.closest("dl")==null||owner.closest("dl")!=element.closest("dl"))continue;
            owners.computeIfAbsent(owner,key->new ArrayList<>()).add(passage.id());
        }
        var result=new ArrayList<SourceDefinitionList>();
        for(var list:document.select("dl")) {
            if(CommentExtractor.hidden(list))continue;
            var entries=new ArrayList<SourceDefinition>();
            groups(list,owners,entries,true);
            if(!entries.isEmpty())result.add(new SourceDefinitionList("definition-list-"+(result.size()+1),entries));
        }
        return List.copyOf(result);
    }

    private static void groups(Element container,Map<Element,List<String>> owners,
                               List<SourceDefinition> output,boolean allowDivGroups) {
        var terms=new ArrayList<Element>();
        var descriptions=new ArrayList<Element>();
        for(var node:container.childNodes()) {
            if(node instanceof Comment||(node instanceof TextNode text&&text.isBlank()))continue;
            if(node instanceof Element element&&element.normalName().equals("dt")) {
                if(!descriptions.isEmpty()) {
                    append(terms,descriptions,owners,output);
                    terms.clear();descriptions.clear();
                }
                terms.add(element);
            } else if(node instanceof Element element&&element.normalName().equals("dd")) {
                // Leading orphan descriptions cannot acquire a later term retroactively.
                if(!terms.isEmpty())descriptions.add(element);
            } else {
                append(terms,descriptions,owners,output);
                terms.clear();descriptions.clear();
                // HTML permits dl > div groups. A wrapper is a hard group boundary.
                if(allowDivGroups&&node instanceof Element element&&element.normalName().equals("div"))
                    groups(element,owners,output,false);
            }
        }
        append(terms,descriptions,owners,output);
    }

    private static void append(List<Element> terms,List<Element> descriptions,
                               Map<Element,List<String>> owners,List<SourceDefinition> output) {
        if(terms.isEmpty()||descriptions.isEmpty())return;
        // If any authored member is not represented, do not create a smaller, invented group.
        if(terms.stream().anyMatch(e->!owners.containsKey(e))||descriptions.stream().anyMatch(e->!owners.containsKey(e)))return;
        var termIds=terms.stream().flatMap(e->owners.get(e).stream()).toList();
        var descriptionIds=descriptions.stream().flatMap(e->owners.get(e).stream()).toList();
        if(!termIds.isEmpty()&&!descriptionIds.isEmpty())output.add(new SourceDefinition(termIds,descriptionIds));
    }
}
