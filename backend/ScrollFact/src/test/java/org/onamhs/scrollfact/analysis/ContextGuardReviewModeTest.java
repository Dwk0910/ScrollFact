package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardReviewModeTest {
    final ObjectMapper json=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/snapshots","스냅샷 안내"),
        List.of(new Passage("s1","#one","스냅샷으로 이전 상태로 돌아갈 수 있어요."),
            new Passage("s2","#two","문서를 닫으면 스냅샷이 사라져요.")),List.of());
    final List<String> answers=List.of(
        """
        {"readingUnits":[{"endSourceId":"s2","title":"스냅샷의 수명","paragraphs":[{"sourceIds":["s1","s2"],"text":"스냅샷으로 이전 상태에 돌아갈 수 있지만 문서를 닫으면 스냅샷은 사라져요."}]}]}
        """,
        """
        {"inspections":[{"sourceId":"$title","status":"none","reason":"문서명입니다.","items":[]},{"sourceId":"s1","status":"none","reason":"이 구절에는 별도 조건이 없습니다.","items":[]},{"sourceId":"s2","status":"found","reason":"문서 종료 시 소멸합니다.","items":[{"quote":"문서를 닫으면 스냅샷이 사라져요.","kind":"condition","reason":"종료 조건입니다."}]}]}
        """,
        """
        {"resolutions":[{"candidateId":"s2:condition-1","status":"proposed","targets":[{"sourceId":"s1","startPart":0,"endPart":0}],"considered":[]}]}
        """,
        """
        {"rows":[{"anchorSourceId":"s1","status":"reviewed","comparisons":[{"proposalIndex":0,"verdict":"applicable","target":"생성한 스냅샷의 유지","time":"문서를 닫는 시점","scope":"이 문서의 스냅샷","reason":"상태 복귀에는 문서 종료라는 유지 한계가 있습니다."}],"card":{"kind":"condition","heading":"문서 종료 시 스냅샷의 수명","relatedProposalIndexes":[0],"explanation":"스냅샷으로 돌아갈 수 있지만 문서를 닫으면 스냅샷은 사라져요.","boundary":"문서 종료 시점의 스냅샷 소멸을 설명해요."}}]}
        """
    );

    @Test void fullNarrativeEntryRunsGraphEvenWithoutNarrativeCardsAndSharesFourCallBudget()throws Exception {
        run(4,true);
    }
    @Test void exhaustedNarrativeBudgetDoesNotStartUnfundedAnchorOrDiscardOriginalReadingUnits()throws Exception {
        run(3,false);
    }
    private void run(int maxCalls,boolean expectCard)throws Exception {
        var received=new CopyOnWriteArrayList<JsonNode>();
        var stages=new CopyOnWriteArrayList<String>();
        var deliveryOrder=new CopyOnWriteArrayList<String>();
        var snapshots=new CopyOnWriteArrayList<ContextGuard.Report>();
        var deliveryInput=new EvaluationInput(input.document(),input.passages(),input.sources(),input.images(),event->stages.add(event.stage()),input.context(),null,new OriginalUpdates(){
            @Override public void bodyReady(List<ReadingNarrative.Unit> units){
                assertThat(units).hasSize(1);deliveryOrder.add("body");
            }
            @Override public void contextReady(ContextGuard.Report report){snapshots.add(report);deliveryOrder.add("cards-"+report.cards().size());}
        });
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            try {
                received.add(json.readTree(exchange.getRequestBody().readAllBytes()));
                int index=received.size()-1;
                deliveryOrder.add("request-"+index);
                byte[] body=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",answers.get(index))))))));
                if("alt=sse".equals(exchange.getRequestURI().getQuery())) {
                    body=("data: "+new String(body,java.nio.charset.StandardCharsets.UTF_8)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type","text/event-stream");
                }
                exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);
            }finally{exchange.close();}
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,maxCalls,3000,15000,1000,0,10000000,1));
            var budget=caller.budget();
            var reader=new GeminiNarrativeReader("test-only","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,
                (stage,data)->stages.add(stage),ContextGuardReviewMode.CONNECTION_GRAPH);
            var result=reader.analyze(deliveryInput,budget);
            assertThat(received).hasSize(maxCalls);assertThat(budget.calls).isEqualTo(maxCalls);
            assertThat(result.readingUnits()).hasSize(1);
            assertThat(result.readingUnits().get(0).sourceIds()).containsExactly("s1","s2");
            assertThat(stages).contains("context-inventory-request","context-graph-request","context-graph-review-output");
            assertThat(stages).contains("reading_context");
            assertThat(deliveryOrder.indexOf("body")).isGreaterThan(deliveryOrder.indexOf("request-0"))
                .isLessThan(deliveryOrder.indexOf("request-1"));
            assertThat(deliveryOrder.stream().filter(event->event.equals("body")).count()).isEqualTo(1);
            assertThat(snapshots).isNotEmpty();
            if(expectCard)assertThat(deliveryOrder.indexOf("cards-1")).isGreaterThan(deliveryOrder.indexOf("request-3"));
            else assertThat(snapshots).allMatch(snapshot->snapshot.cards().isEmpty());
            assertThat(snapshots).allMatch(snapshot->snapshot.status().equals("partial")
                &&snapshot.coverage().unreviewedSourceIds().equals(List.of("$title","s1","s2")));
            assertThat(result.contextGuard().status()).isEqualTo("partial");
            assertThat(result.contextGuard().coverage().unreviewedSourceIds()).containsExactly("$title","s1","s2");
            assertThat(result.contextGuard().cards()).hasSize(expectCard?1:0);
            if(expectCard) {
                assertThat(result.contextGuard().cards().get(0).anchor().sourceId()).isEqualTo("s1");
                assertThat(result.contextGuard().cards().get(0).related()).containsExactly(new ContextGuard.Quote("s2",input.passages().get(1).text()));
            } else assertThat(result.contextGuard().conditionInventory().path("graphReviewStopReason").asText()).isEqualTo("gemini_budget_exhausted");
            for(var request:received) {
                FailureLessons.verifyPayload(json.writeValueAsBytes(request));
                var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
                assertThat(body.toString()).contains(input.passages().get(0).text(),input.passages().get(1).text()).doesNotContain("#one","test-only");
            }
        }finally{server.stop(0);}
    }
    @Test void invalidModeCannotSilentlySelectAnotherProviderPath() {
        assertThat(ContextGuardReviewMode.configured(null)).isEqualTo(ContextGuardReviewMode.SOURCE_REVIEW);
        assertThat(ContextGuardReviewMode.configured("connection_graph")).isEqualTo(ContextGuardReviewMode.CONNECTION_GRAPH);
        assertThatThrownBy(()->ContextGuardReviewMode.configured("typo")).isInstanceOf(IllegalArgumentException.class);
    }
}
