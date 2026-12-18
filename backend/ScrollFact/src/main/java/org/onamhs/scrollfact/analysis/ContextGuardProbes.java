package org.onamhs.scrollfact.analysis;
import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** High-recall reading probes, never a relationship or verdict. Full-source review remains mandatory. */
final class ContextGuardProbes {
 private static final Pattern BROAD=Pattern.compile("(?iu)\\b(all|every|everyone|anyone|always|unlimited|entire|across all)\\b|모든|누구나|언제나|항상|무제한|전면|전체");
 private static final Pattern CONDITION=Pattern.compile("(?iu)\\b(only|except|unless|provided|if|subject to|does not|do not|cannot|may not)\\b|다만|단,|경우|제외|한해|한하여|전용|미포함|불가");
 record Probe(String sourceId,List<String> signals) {}
 static List<Probe> collect(EvaluationInput input) {
  var sources=new LinkedHashMap<String,String>();if(!input.document().title().isBlank())sources.put("$title",input.document().title());
  ReadingNarrative.body(input.passages()).forEach(p->sources.put(p.id(),p.text()));
  var result=new ArrayList<Probe>();sources.forEach((id,text)->{
   var signals=new ArrayList<String>();if(BROAD.matcher(text).find())signals.add("broad_scope_wording");
   if(CONDITION.matcher(text).find())signals.add("conditional_or_limiting_wording");
   if(!signals.isEmpty())result.add(new Probe(id,List.copyOf(signals)));
  });return List.copyOf(result);
 }
}
