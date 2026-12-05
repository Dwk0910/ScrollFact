package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Literal DOM revision/code markup; it does not certify truth, authorship or revision chronology. */
final class SourceMarkupContext {
    private static final Set<String> TAGS=Set.of("del","ins","s","code");
    static List<SourceMarkup> extract(Element document,List<Passage> body,List<Passage> comments) {
        var result=new LinkedHashSet<SourceMarkup>();var all=new ArrayList<>(body);all.addAll(comments);
        var commentIds=new HashSet<String>();comments.forEach(p->commentIds.add(p.id()));
        for(var passage:all) {
            var element=document.selectFirst(passage.selector().split("::sf-paragraph\\(",2)[0]);
            if(element==null||CommentExtractor.hidden(element))continue;
            for(Element ancestor=element;ancestor!=null;ancestor=ancestor.parent())
                if(TAGS.contains(ancestor.normalName()))
                    result.add(new SourceMarkup(passage.id(),ancestor.normalName(),passage.text(),0,passage.text().length()));
            // A split direct-text fragment lacks its own DOM root. Do not assign a sibling's mark by matching words.
            if(passage.selector().contains("::sf-paragraph("))continue;
            for(var mark:element.select("del,ins,s,code")) {
                if(mark==element||CommentExtractor.hidden(mark))continue;
                if(commentIds.contains(passage.id())&&mark.closest(CommentExtractor.ROOTS)!=element.closest(CommentExtractor.ROOTS))continue;
                var clean=mark.clone();clean.select("script,style,form,button,[hidden],[aria-hidden=true]").remove();
                clean.getAllElements().stream().filter(CommentExtractor::hidden).toList().forEach(Element::remove);
                String text=commentIds.contains(passage.id())?CommentExtractor.text(clean):clean.text().trim();
                int start=passage.text().indexOf(text);
                // Repeated identical text cannot safely be assigned a DOM occurrence by text matching.
                if(text.isBlank()||start<0||start!=passage.text().lastIndexOf(text))continue;
                result.add(new SourceMarkup(passage.id(),mark.normalName(),text,start,start+text.length()));
            }
        }
        return List.copyOf(result);
    }
}
