package org.onamhs.scrollfact.analysis;
import java.util.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** Local reading references, not inferred applicability or verified evidence. */
final class SourceReferenceContext {
 static List<SourceReference> extract(Element document,List<Passage> body,List<Passage> comments) {
  var all=new ArrayList<>(body);all.addAll(comments);
  var elements=new LinkedHashMap<String,Element>();
  var destinations=new LinkedHashMap<String,Element>();
  for(var p:all) {
   String selector=p.selector().replaceFirst("::sf-paragraph\\(\\d+\\)$","");
   var destination=document.selectFirst(selector);
   if(destination!=null&&!CommentExtractor.hidden(destination))destinations.put(p.id(),destination);
   // A shared DOM wrapper cannot identify which split text fragment owns a link.
   if(p.selector().contains("::sf-paragraph("))continue;
   var e=document.selectFirst(p.selector());if(e!=null&&!CommentExtractor.hidden(e))elements.put(p.id(),e);
  }
  var byId=new HashMap<String,List<Element>>();
  for(var e:document.select("[id]"))byId.computeIfAbsent(e.id(),key->new ArrayList<>()).add(e);
  var result=new LinkedHashSet<SourceReference>();
  for(var source:elements.entrySet())for(var link:source.getValue().select("a[href]")) {
   if(link.closest(CommentExtractor.ROOTS)!=source.getValue().closest(CommentExtractor.ROOTS)&&link.closest("blockquote,q")==null)continue;
   String href=link.attr("href");
   if(!href.startsWith("#")||href.length()==1||link.attr("role").equals("doc-backlink")||CommentExtractor.hidden(link))continue;
   String id;
   try{id=URLDecoder.decode(href.substring(1).replace("+","%2B"),StandardCharsets.UTF_8);}catch(IllegalArgumentException invalid){continue;}
   var targets=byId.getOrDefault(id,List.of());
   if(targets.size()!=1||CommentExtractor.hidden(targets.get(0)))continue;
   var target=targets.get(0);var ids=new ArrayList<String>();
   for(var dest:destinations.entrySet()) {
    var e=dest.getValue();
    // A fragment targeting the whole wrapper owns all its split paragraphs.
    // A target nested inside that wrapper cannot identify one split paragraph.
    boolean split=!elements.containsKey(dest.getKey());
    if(!dest.getKey().equals(source.getKey())&&(e==target||e.parents().contains(target)||(!split&&target.parents().contains(e))))ids.add(dest.getKey());
   }
   if(!ids.isEmpty())result.add(new SourceReference(source.getKey(),ids,link.text()));
  }
  result.addAll(listNotes(body,elements));
  return List.copyOf(result);
 }
 private static List<SourceReference> listNotes(List<Passage> body,Map<String,Element> elements) {
  var ids=new IdentityHashMap<Element,String>();
  for(var p:body)if(elements.containsKey(p.id()))ids.put(elements.get(p.id()),p.id());
  var marker=java.util.regex.Pattern.compile("(?<=[\\p{L}\\p{N}])(?:[.!?])?(\\*{1,3}|†|‡)(?=\\s|[.,;:]|$)");
  var note=java.util.regex.Pattern.compile("^(\\*{1,3}|†|‡)\\s*(?=\\p{L})");
  var result=new ArrayList<SourceReference>();
  for(var source:body) {
   var element=elements.get(source.id());if(element==null||element.closest(CommentExtractor.ROOTS)!=null)continue;
   var list=element.closest("ul,ol");if(list==null)continue;
   // Markers in executable/literal code are not author footnote notation.
   var prose=element.clone();prose.select("code,pre,samp,kbd").remove();
   String markedText=prose.text();
   var wanted=new LinkedHashSet<String>();var found=marker.matcher(markedText);
   while(found.find())if(!markedText.substring(0,found.start()).contains(found.group(1)))wanted.add(found.group(1));
   if(wanted.isEmpty())continue;
   var notes=new LinkedHashMap<String,List<String>>();
   for(var sibling=list.nextElementSibling();sibling!=null;sibling=sibling.nextElementSibling()) {
    // A new heading/list/article starts another context. Do not search globally.
    if(sibling.normalName().matches("h[1-6]")||Set.of("ul","ol","section","article").contains(sibling.normalName()))break;
    if(!sibling.normalName().equals("p")||!ids.containsKey(sibling)||CommentExtractor.hidden(sibling))continue;
    String text=sibling.text();var prefix=note.matcher(text);if(!prefix.find())continue;
    String symbol=prefix.group(1);
    // Paired literal markdown emphasis is not a footnote declaration.
    if(text.substring(symbol.length()).contains(symbol))continue;
    notes.computeIfAbsent(symbol,key->new ArrayList<>()).add(ids.get(sibling));
   }
   for(String symbol:wanted) {
    var target=notes.getOrDefault(symbol,List.of());
    if(target.size()==1)result.add(new SourceReference(source.id(),target,symbol));
   }
  }
  return result;
 }
}
