package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Review hints only: absence of a literal is neither a factual error nor proof of omission. */
final class ReadingUnitAudit {
    private static final Pattern NUMBER=Pattern.compile(
        "[0-9][0-9,.]*(?:\\s*(?:조|억|만|천)\\s*[0-9][0-9,.]*)*(?:\\s*(?:조원|억원|만원|원|개월|시간|분기|년|월|일|시|분|초|개|명|회|건|%))?");
    record Hint(String unitId,String sourceId,String literal,String kind) {}
    static List<Hint> missingLiterals(List<ReadingUnitContract.Unit> units,List<Passage> passages) {
        var originals=new HashMap<String,Passage>();passages.forEach(p->originals.put(p.id(),p));
        var hints=new ArrayList<Hint>();
        for(var unit:units) {
            String summary=normalize(unit.summary());
            for(String sourceId:unit.sourceIds()) {
                var passage=originals.get(sourceId);
                if(passage==null) throw new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits");
                var literals=new LinkedHashSet<String>();var matcher=NUMBER.matcher(passage.text());
                while(matcher.find()) literals.add(matcher.group().replaceAll("[.,]+$",""));
                for(String literal:literals) if(!containsNumericLiteral(summary,normalize(literal)))
                    hints.add(new Hint(unit.id(),sourceId,literal,"numeric_literal_not_found"));
            }
        }
        return List.copyOf(hints);
    }
    private static boolean containsNumericLiteral(String text,String literal) {
        // A date/version/percentage inside a larger number is not the same literal.
        // This is still a review hint, not numeric equivalence or meaning validation.
        String end=Character.isDigit(literal.charAt(literal.length()-1))?"(?![0-9]|\\.[0-9])":"";
        return Pattern.compile("(?<![0-9])(?<![0-9]\\.)"+Pattern.quote(literal)+end).matcher(text).find();
    }
    private static String normalize(String text) {return text.replaceAll("[\\s,*_`]","");}
}
