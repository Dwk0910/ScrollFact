package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Preserve explicit quotation markup without removing it from the original text. */
final class QuotedTextContext {
    private QuotedTextContext() {}

    static List<SourceQuotation> extract(Element document, List<Passage> body, List<Passage> comments) {
        var result = new LinkedHashSet<SourceQuotation>();
        var passages = new ArrayList<>(body);
        passages.addAll(comments);
        for (var passage : passages) {
            // The synthetic suffix identifies a direct-text fragment in the same element.
            String selector = passage.selector().split("::sf-paragraph\\(", 2)[0];
            var element = document.selectFirst(selector);
            if (element == null || CommentExtractor.hidden(element)) continue;
            if (element.closest("blockquote,q") != null) {
                result.add(new SourceQuotation(passage.id(), passage.text()));
                continue;
            }
            for (var quotation : element.select("blockquote,q")) {
                if (CommentExtractor.hidden(quotation)) continue;
                if (comments.contains(passage)
                        && quotation.closest(CommentExtractor.ROOTS) != element.closest(CommentExtractor.ROOTS)) continue;
                var clean = quotation.clone();
                clean.select("script,style,form,button,[hidden],[aria-hidden=true]").remove();
                clean.getAllElements().stream().filter(CommentExtractor::hidden).toList().forEach(Element::remove);
                String text = comments.contains(passage) ? CommentExtractor.text(clean) : clean.text().trim();
                // Only annotations for text that actually survived extraction are retained.
                if (!text.isEmpty() && passage.text().contains(text))
                    result.add(new SourceQuotation(passage.id(), text));
            }
        }
        return List.copyOf(result);
    }
}
