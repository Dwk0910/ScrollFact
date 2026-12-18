package org.onamhs.scrollfact.analysis;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** Last-resort reading region explicitly named by an accessibility skip link. */
final class SkipContentRoot {
    private static final Set<String> CONTAINERS=Set.of("div","section","article","main");
    private static final Set<String> CHROME=Set.of("nav","header","footer","aside","form","script","style");

    static Element find(Document document) {
        var matches=Collections.newSetFromMap(new IdentityHashMap<Element,Boolean>());
        for(var link:document.select("a[href]")) {
            if(!skipLink(link)||!contentLabel(link)||CommentExtractor.hidden(link))continue;
            String id=localFragment(link.attr("href"),document.baseUri());
            if(id==null)continue;
            var targets=document.getElementsByAttributeValue("id",id);
            if(targets.size()!=1)continue;
            var target=targets.first();
            // A jump to one paragraph/heading is not a declaration of the whole body.
            if(!CONTAINERS.contains(target.normalName())||excluded(target)||CommentExtractor.inside(target)
                ||target.text().length()<80||target.select("h1,h2,h3,h4,h5,h6").isEmpty()
                ||target.select("p,li,td,th,pre,blockquote").size()<2)continue;
            matches.add(target);
        }
        if(matches.size()!=1)return null;
        var selected=matches.iterator().next();
        // A skip target can name only the first portion of a document. Preserve
        // even ordinary outside prose; missing semantic markup is not permission
        // to discard it. Only explicitly labelled site chrome/skip controls are
        // exempt, and authored landmarks/notes override those chrome labels.
        for(var other:document.select("body,div,p,main,[role=main],section,article,blockquote,pre,table,[role=doc-footnote],[role=doc-endnotes],[role=doc-bibliography]")) {
            boolean plainContainer=Set.of("body","div").contains(other.normalName())
                &&!Set.of("main","doc-footnote","doc-endnotes","doc-bibliography").contains(other.attr("role"));
            if(other==selected||other.parents().contains(selected)
                ||(selected.parents().contains(other)&&!plainContainer)
                ||CommentExtractor.hidden(other)||CommentExtractor.inside(other))continue;
            if((plainContainer?inlineText(other):other.text()).isBlank())continue;
            if(!authoredLandmark(other)&&(skipLink(other)||siteChrome(other)))continue;
            return null;
        }
        return selected;
    }

    private static String inlineText(Element element) {
        var text=new StringBuilder();
        for(var child:element.childNodes()) {
            if(child instanceof org.jsoup.nodes.TextNode t)text.append(t.getWholeText());
            else if(child instanceof Element e&&!HtmlParser.BLOCKS.contains(e.normalName())
                &&!Set.of("script","style","noscript").contains(e.normalName())&&!CommentExtractor.hidden(e)&&!skipLink(e))text.append(e.text());
        }
        return text.toString();
    }

    private static boolean authoredLandmark(Element element) {
        return Set.of("main","article").contains(element.normalName())
            ||Set.of("main","doc-footnote","doc-endnotes","doc-bibliography").contains(element.attr("role"));
    }
    private static boolean siteChrome(Element element) {
        for(Element e=element;e!=null&&!e.normalName().equals("body");e=e.parent()) {
            if(authoredLandmark(e))return false;
            if(Set.of("header","footer").contains(e.normalName())
                ||Set.of("banner","contentinfo").contains(e.attr("role")))return true;
            var labels=new HashSet<>(e.classNames());labels.add(e.id());
            if(labels.stream().anyMatch(s->s.matches("(?i)(?:(?:site|page|global)[-_])?(?:header|footer)(?:[-_](?:wrap|wrapper|container|top|bottom|btm))?")))return true;
        }
        return false;
    }

    private static boolean skipLink(Element link) {
        for(Element e=link;e!=null&&!e.normalName().equals("body");e=e.parent()) {
            var labels=new HashSet<>(e.classNames());labels.add(e.id());
            if(labels.stream().anyMatch(s->s.matches("(?i)skip[-_]?(?:nav(?:igation)?|menu|links?)")))return true;
        }
        return false;
    }
    private static boolean contentLabel(Element link) {
        String label=link.hasAttr("aria-label")?link.attr("aria-label"):link.text();
        label=label.replaceAll("[\\s\\u00a0]+"," ").trim();
        return label.matches("(?i)skip(?: directly)? to (?:main )?content")
            ||label.replace(" ","").matches("(?:본문|주요콘텐츠)(?:으로)?바로가기");
    }
    private static String localFragment(String href,String baseUri) {
        try {
            var relative=URI.create(href.trim());
            if(relative.getRawFragment()==null||relative.getRawFragment().isEmpty())return null;
            if(!href.trim().startsWith("#")) {
                var base=URI.create(baseUri).normalize();var target=base.resolve(relative).normalize();
                if(base.getHost()==null||!Objects.equals(base.getScheme(),target.getScheme())
                    ||!Objects.equals(base.getRawAuthority(),target.getRawAuthority())
                    ||!Objects.equals(base.getRawPath(),target.getRawPath())
                    ||!Objects.equals(base.getRawQuery(),target.getRawQuery()))return null;
            }
            return URLDecoder.decode(relative.getRawFragment().replace("+","%2B"),StandardCharsets.UTF_8);
        }catch(IllegalArgumentException malformed){return null;}
    }
    private static boolean excluded(Element element) {
        if(CommentExtractor.hidden(element))return true;
        for(Element e=element;e!=null;e=e.parent())
            if(CHROME.contains(e.normalName())||NavigationChrome.isChrome(e))return true;
        return false;
    }
}
