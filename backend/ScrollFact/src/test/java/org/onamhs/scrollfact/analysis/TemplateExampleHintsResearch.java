package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only lexical hints. Does not resolve adjacent fields or infer a device/version. */
final class TemplateExampleHintsResearch {
    private static final Pattern FIELD = Pattern.compile("^\\s*(?:[-*+]\\s+)?([\\p{L}\\p{N} _/()－-]{1,60}?)\\s*[:：]?\\s*(\\[(?:e\\.g\\.?|예(?:시)?\\s*[:：])\\s*[^\\]\\r\\n]+\\])(.*)$", Pattern.CASE_INSENSITIVE);
    record Hint(String sourceId, int lineNumber, String label, String exampleText, String followingText, boolean noValueAfterExample) {}
    static List<Hint> collect(List<Passage> passages) {
        var result=new ArrayList<Hint>();
        for(var passage:passages) {
            boolean code=false;String[] lines=passage.text().split("\\R",-1);
            for(int i=0;i<lines.length;i++) {
                String line=lines[i];
                if(line.stripLeading().startsWith("```")||line.stripLeading().startsWith("~~~")){code=!code;continue;}
                if(code)continue;
                var match=FIELD.matcher(line);
                if(!match.matches())continue;
                String suffix=match.group(3).strip().replaceFirst("^[:：]\\s*", "");
                result.add(new Hint(passage.id(),i+1,match.group(1).strip(),match.group(2),suffix,suffix.isEmpty()));
            }
        }
        return List.copyOf(result);
    }
    static final String INSTRUCTIONS="\ntemplateExampleHints는 원문 줄에서 대괄호 예시 표시와 그 뒤의 텍스트를 기계적으로 분리한 정보다. exampleText는 예시이며 실제 사용값이 아니다. noValueAfterExample=true이면 그 줄에 예시 뒤 실제 값이 없다. followingText가 있으면 그 텍스트는 그대로 살펴보되 예시 내용과 합치지 않는다. 이 정보는 다음 줄의 Version이나 릴리스가 무엇의 버전인지 판단하지 않는다. 원문의 별도 값은 남기되 대상을 임의로 연결하지 않는다.\n";
}
