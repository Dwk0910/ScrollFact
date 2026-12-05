package org.onamhs.scrollfact.analysis;

import org.jsoup.nodes.Element;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Explicit publication labels only. Never infer dates from URLs or article prose. */
final class PublicationContext {
    private static final Set<String> LABELS=Set.of("입력","게시","발행","게시일","발행일","published","published on","posted");
    static String extract(Element document) {
        var metadata=new LinkedHashSet<String>();
        for(var node:document.select("meta[property=article:published_time], meta[itemprop=datePublished], time[itemprop=datePublished][datetime]")) {
            if(irrelevant(node))continue;
            String value=valid(node.normalName().equals("meta")?node.attr("content"):node.attr("datetime"));
            if(!value.isEmpty())metadata.add(value);
        }
        if(!metadata.isEmpty())return metadata.size()==1?metadata.iterator().next():"";
        var labelled=new LinkedHashSet<String>();
        for(var node:document.select("[datetime], [data-date-time]")) {
            if(irrelevant(node))continue;
            var label=node.previousElementSibling();
            if(label==null||!LABELS.contains(label.text().trim().replaceAll("[:：]$","").trim().toLowerCase(Locale.ROOT)))continue;
            String value=valid(node.hasAttr("datetime")?node.attr("datetime"):node.attr("data-date-time"));
            if(!value.isEmpty())labelled.add(value);
        }
        return labelled.size()==1?labelled.iterator().next():"";
    }
    private static boolean irrelevant(Element node) {
        return CommentExtractor.inside(node)||CommentExtractor.hidden(node)||node.closest("nav,aside,footer,form,iframe")!=null;
    }
    private static String valid(String raw) {
        String value=raw.trim();
        if(value.length()>100)return "";
        try {
            if(value.matches("\\d{4}-\\d{2}-\\d{2}")){LocalDate.parse(value);return value;}
            String iso=value.replaceFirst(" ","T");
            try{OffsetDateTime.parse(iso);return value;}catch(DateTimeParseException ignored){}
            LocalDateTime.parse(iso);return value;
        }catch(DateTimeParseException ignored){return "";}
    }
}
