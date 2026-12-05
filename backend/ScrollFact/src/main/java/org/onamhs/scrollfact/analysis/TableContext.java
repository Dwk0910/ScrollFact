package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

final class TableContext {
    static List<SourceTable> extract(Map<Element,List<String>> tables,Map<Element,List<String>> cells) {
        var result=new ArrayList<SourceTable>();
        tables.forEach((table,ids)->{
            var rows=new ArrayList<List<TableCell>>();
            for(var row:table.select("tr")) {
                if(row.closest("table")!=table||CommentExtractor.hidden(row))continue;
                var values=new ArrayList<TableCell>();
                for(var cell:row.children()) {
                    if(!Set.of("td","th").contains(cell.normalName())||CommentExtractor.hidden(cell))continue;
                    values.add(new TableCell(cells.getOrDefault(cell,List.of()),cell.normalName().equals("th"),
                        cell.attr("scope"),cell.attr("rowspan"),cell.attr("colspan")));
                }
                if(!values.isEmpty())rows.add(values);
            }
            if(!rows.isEmpty())result.add(new SourceTable("table-"+(result.size()+1),ids,rows));
        });
        return List.copyOf(result);
    }
}
