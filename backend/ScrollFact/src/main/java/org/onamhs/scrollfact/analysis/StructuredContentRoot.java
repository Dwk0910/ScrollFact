package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.util.*;

/** Structured metadata locates a declared body by its text; the entire DOM body is retained, never the metadata excerpt. */
final class StructuredContentRoot {
    private static final ObjectMapper JSON=new ObjectMapper();
    static Element find(Document document) {
        var questions=new ArrayList<Element>();
        for(var question:document.select("[itemprop=mainEntity][itemtype$=/Question]")) {
            if(question.closest("[itemtype$=/QAPage]")==null||CommentExtractor.hidden(question))continue;
            var bodies=question.select("[itemprop=text]").stream().filter(e->e.closest("[itemscope]")==question&&!CommentExtractor.hidden(e)).toList();
            if(bodies.size()==1)questions.add(bodies.get(0));
        }
        if(questions.size()==1)return questions.get(0);
        var texts=new LinkedHashMap<String,Boolean>();
        for(var script:document.select("script[type=application/ld+json]")) {
            if(script.data().length()>1_000_000)continue;
            try {read(JSON.readTree(script.data()),texts,0);}catch(Exception ignored){}
        }
        var matched=Collections.newSetFromMap(new IdentityHashMap<Element,Boolean>());
        for(var entry:texts.entrySet()) {
            String text=entry.getKey();boolean question=entry.getValue();
            String wanted=compact(Jsoup.parseBodyFragment(text).text());
            if(wanted.length()<80)continue;
            var candidates=new ArrayList<Element>();
            for(Element e:document.select("article,section,div,td,main,p")) {
                if(!declaredBody(e))continue;
                if(CommentExtractor.hidden(e)||e.closest("nav,header,footer,aside,form,script,style,[role=navigation]")!=null)continue;
                var comparison=e.clone();comparison.select("a[rel~=tag]").remove();
                String actual=compact(comparison.text());
                boolean matches=question?actual.equals(wanted):actual.startsWith(wanted);
                // Some publishers omit visible image captions from articleBody.
                // Compare a copy without captions explicitly repeated by image alt,
                // but always return the original container with every caption intact.
                if(!matches&&!question) {
                    removeRepeatedImageCaptions(comparison);
                    matches=compact(comparison.text()).startsWith(wanted);
                }
                if(matches)candidates.add(e);
            }
            // Retain the outer declared body: a metadata excerpt must never truncate later siblings.
            // Two disjoint matching bodies remain ambiguous.
            candidates.removeIf(e->candidates.stream().anyMatch(other->other!=e&&e.parents().contains(other)));
            if(candidates.size()==1)matched.add(candidates.get(0));
        }
        return matched.size()==1?matched.iterator().next():null;
    }
    private static boolean declaredBody(Element e) {
        if(Set.of("article","main").contains(e.normalName())||e.attr("itemprop").equals("articleBody")||e.hasAttr("data-comment-body"))return true;
        var tokens=new HashSet<>(e.classNames());tokens.add(e.id());
        return tokens.stream().map(t->t.replaceFirst("^_+", "")).anyMatch(t->t.matches("(?i)(?:article|post|entry|story|news|comment)[-_](?:detail[-_])?(?:body|content|contents|cont)|(?:body|content|contents)[-_](?:article|post|entry|story|news)"));
    }
    private static void removeRepeatedImageCaptions(Element comparison) {
        for(var image:new ArrayList<>(comparison.select("img[alt]"))) {
            String alt=compact(image.attr("alt"));
            if(alt.isBlank())continue;
            for(Element parent=image.parent();parent!=null&&parent!=comparison;parent=parent.parent()) {
                String text=compact(parent.text());
                if(text.isBlank())continue;
                // Require a single image and exact caption/alt identity. A nearby
                // prose paragraph, multi-image gallery, or generic summary is not
                // caption evidence, and no original DOM node is removed.
                if(text.equals(alt)&&parent.select("img").size()==1)parent.remove();
                break;
            }
        }
    }
    private static String compact(String s){return s.replaceAll("[\\s\\u00a0]+","");}
    private static void read(JsonNode n,Map<String,Boolean> texts,int depth) {
        if(depth>8||n==null)return;
        if(n.isArray()){for(var item:n)read(item,texts,depth+1);return;}
        if(!n.isObject())return;
        var type=n.path("@type");var types=new HashSet<String>();
        if(type.isArray())type.forEach(t->types.add(t.asText()));else types.add(type.asText());
        if(types.stream().anyMatch(Set.of("Article","NewsArticle","BlogPosting","DiscussionForumPosting")::contains)) {
            String text=n.path("articleBody").asText(n.path("text").asText());if(!text.isBlank())texts.putIfAbsent(text,false);
        }
        if(types.contains("QAPage")) {
            var question=n.path("mainEntity");
            if("Question".equals(question.path("@type").asText())&&!question.path("text").asText().isBlank())texts.put(question.path("text").asText(),true);
        }
        // Do not treat accepted/suggested answers or arbitrary nested entities as the page's main post.
        if(n.has("@graph"))read(n.path("@graph"),texts,depth+1);
    }
}
