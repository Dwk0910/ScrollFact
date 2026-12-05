package org.onamhs.scrollfact.analysis;

import java.util.Set;
import org.jsoup.nodes.Element;

/** Explicit navigation semantics, or a menu-labelled list made entirely of navigation actions. */
final class NavigationChrome {
    private static final Set<String> ROLES=Set.of("navigation","menu","menubar","tablist","banner","contentinfo");
    static boolean isChrome(Element element) {
        if(ROLES.contains(element.attr("role").trim())) return true;
        if(!Set.of("ul","ol").contains(element.normalName()) || element.childrenSize()<2) return false;
        boolean menu=false;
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
}
