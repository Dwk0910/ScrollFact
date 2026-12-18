package org.onamhs.scrollfact.analysis;

import java.util.Set;
import org.jsoup.nodes.Element;

/** Explicit navigation semantics, or a menu-labelled list made entirely of navigation actions. */
final class NavigationChrome {
    private static final Set<String> ROLES=Set.of("navigation","menu","menubar","tablist","banner","contentinfo");
    static boolean isChrome(Element element) {
        if(ROLES.contains(element.attr("role").trim())) return true;
        if(isHeadingIndex(element)) return true;
        if(isRelatedFeed(element)) return true;
        if(isLanguageMenu(element)) return true;
        if(!Set.of("ul","ol").contains(element.normalName()) || element.childrenSize()<2) return false;
        boolean menu=element.hasClass("nav");
        for(Element parent=element;parent!=null;parent=parent.parent()) {
            if(Set.of("article","main","body").contains(parent.normalName())) break;
            if(parent.classNames().stream().anyMatch(token->token.matches("(?i)(?:.*[-_])?menu(?:[-_].*)?"))) {menu=true;break;}
        }
        if(!menu) return false;
        for(Element row:element.children()) {
            if(!row.normalName().equals("li") || row.text().isBlank() || row.text().length()>80
                || !row.select("ul,ol,blockquote,pre,table").isEmpty()) return false;
            // Never execute handlers. Recognize only a literal location assignment.
            String handler=row.attr("onclick").trim();
            boolean navigates=handler.matches("(?:window\\.)?location(?:\\.href)?\\s*=\\s*(['\"])[^'\"\\r\\n]+\\1\\s*;?");
            Element link=row.selectFirst("a[href]");
            boolean linked=link!=null && link.text().equals(row.text());
            if(!navigates && !linked) return false;
        }
        return true;
    }

    /** Require a language-labelled list AND language-tagged choices, never lang alone. */
    private static boolean isLanguageMenu(Element element) {
        if(!Set.of("ul","ol").contains(element.normalName())||element.childrenSize()<3
            ||element.closest("[role=doc-bibliography],[role=doc-endnotes],[role=doc-footnote],blockquote,cite")!=null)return false;
        boolean labelled=false;
        for(Element parent=element;parent!=null;parent=parent.parent()) {
            if(Set.of("article","main","body").contains(parent.normalName()))break;
            var labels=new java.util.HashSet<>(parent.classNames());labels.add(parent.id());
            if(labels.stream().anyMatch(s->s.matches("(?i)(?:.*[-_])?(?:languages?|locales?)(?:[-_].*)?"))) {labelled=true;break;}
        }
        if(!labelled)return false;
        var languages=new java.util.HashSet<String>();int links=0,current=0;
        for(var row:element.children()) {
            if(!row.normalName().equals("li")||row.childrenSize()!=1||!row.ownText().isBlank()
                ||!row.select("ul,ol,blockquote,cite,pre,table").isEmpty())return false;
            var choice=row.child(0);
            if(!choice.text().equals(row.text())||choice.text().isBlank()||choice.text().length()>80)return false;
            String language=choice.hasAttr("hreflang")?choice.attr("hreflang"):choice.attr("lang");
            if(!language.matches("(?i)[a-z]{2,3}(?:-[a-z0-9]{2,8})*")||!languages.add(language.toLowerCase(java.util.Locale.ROOT)))return false;
            if(choice.normalName().equals("a")&&!choice.attr("href").isBlank()&&!choice.attr("href").startsWith("#"))links++;
            else if(choice.normalName().equals("span")&&++current<=1)continue;
            else return false;
        }
        if(links<2)return false;
        try {
            var base=java.net.URI.create(element.baseUri()).normalize();
            if(base.getHost()==null)return false;
            var destinations=new java.util.HashSet<java.net.URI>();
            for(var link:element.select("a[href]")) {
                var target=base.resolve(link.attr("href")).normalize();
                if(!java.util.Objects.equals(base.getScheme(),target.getScheme())
                    ||!java.util.Objects.equals(base.getRawAuthority(),target.getRawAuthority())
                    ||!java.util.Objects.equals(base.getRawQuery(),target.getRawQuery())
                    ||!languagePath(base.getPath(),languages).equals(languagePath(target.getPath(),languages)))return false;
                destinations.add(target);
            }
            return destinations.size()>=2;
        } catch(IllegalArgumentException malformed) {return false;}
    }
    private static String languagePath(String path,Set<String> languages) {
        var parts=new java.util.ArrayList<>(java.util.Arrays.asList(path.split("/",-1)));
        if(parts.size()>1&&languages.contains(parts.get(1).toLowerCase(java.util.Locale.ROOT)))parts.remove(1);
        if(!parts.isEmpty()&&languages.contains(parts.get(parts.size()-1).toLowerCase(java.util.Locale.ROOT)))parts.remove(parts.size()-1);
        return String.join("/",parts);
    }

    /** An all-link index to real headings, not a list of linked evidence/prose. */
    private static boolean isHeadingIndex(Element element) {
        if(!Set.of("ul","ol").contains(element.normalName()) || element.select("a[href]").size()<2
            || element.closest("[role=doc-bibliography],[role=doc-endnotes],[role=doc-footnote]")!=null) return false;
        var remaining=element.clone();remaining.select("a[href]").remove();
        if(!remaining.text().isBlank()) return false;
        var document=element.ownerDocument();if(document==null)return false;
        for(var link:element.select("a[href]")) {
            String href=link.attr("href");if(!href.startsWith("#")||href.length()==1||link.text().isBlank())return false;
            String id;
            try{id=java.net.URLDecoder.decode(href.substring(1).replace("+","%2B"),java.nio.charset.StandardCharsets.UTF_8);}
            catch(IllegalArgumentException invalid){return false;}
            var targets=document.select("[id]").stream().filter(e->e.id().equals(id)).toList();
            if(targets.size()!=1)return false;
            var target=targets.get(0);
            if(!target.normalName().matches("h[1-6]")||CommentExtractor.hidden(target)
                || !target.text().equals(link.text()))return false;
        }
        return true;
    }

    // A recommendation label alone is insufficient: authored related-work sections
    // and bibliographies must survive. Require repeated linked headlines paired
    // with dated summaries. Additional authored prose must remain available.
    private static boolean isRelatedFeed(Element element) {
        if(element.closest("[role=doc-bibliography],[role=doc-endnotes],[role=doc-footnote]")!=null) return false;
        if(element.parent()!=null) {
            var siblings=relatedPairs(element.parent());
            if(siblings.contains(element)) return true;
            // Some recommendation feeds append another set of bare headline links.
            // Only recognize those inside an already structurally verified feed.
            if(!siblings.isEmpty() && element.elementSiblingIndex()>siblings.get(siblings.size()-1).elementSiblingIndex()) {
                var links=element.select("a[href]");
                if(links.size()==1 && !element.text().isBlank() && element.text().equals(links.first().text())
                    && !links.first().attr("href").startsWith("#") && !links.first().attr("href").isBlank()) return true;
            }
        }
        var pairs=relatedPairs(element);
        return !pairs.isEmpty() && pairs.size()==element.childrenSize();
    }
    private static java.util.List<Element> relatedPairs(Element element) {
        var names=new java.util.HashSet<>(element.classNames());names.add(element.id());
        if(names.stream().noneMatch(n->n.matches("(?i)(?:related|recommended)[-_](?:articles|stories|posts|releases|content)"))) return java.util.List.of();
        var rows=element.children();
        var matched=new java.util.ArrayList<Element>();
        var urls=new java.util.HashSet<String>();
        for(int i=0;i+1<rows.size();i+=2) {
            var headline=rows.get(i);var summary=rows.get(i+1);
            var links=headline.select("a[href]");
            if(links.size()!=1 || !headline.text().equals(links.first().text())) break;
            String href=links.first().attr("href");
            if(href.isBlank() || href.startsWith("#") || !urls.add(href)) break;
            if(summary.text().isBlank() || !summary.select("a[href]").isEmpty()) break;
            boolean dated=!summary.select("time[datetime]").isEmpty();
            for(var child:summary.children()) {
                boolean dateLabel=child.classNames().stream().anyMatch(n->n.matches("(?i)(?:.*[-_])?date"));
                if(dateLabel && child.text().matches(".*\\b(?:19|20)\\d{2}\\b.*")) dated=true;
            }
            if(!dated) break;
            matched.add(headline);matched.add(summary);
        }
        return matched.size()>=6?matched:java.util.List.of();
    }
}
