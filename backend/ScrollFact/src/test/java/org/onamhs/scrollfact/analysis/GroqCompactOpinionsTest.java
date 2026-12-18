package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class GroqCompactOpinionsTest {
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="SCROLLFACT_INTERACTION_LIVE",matches="true")
    void liveSavedPublicCommentsAndReply() throws Exception {
        var json=new ObjectMapper();
        var folder=java.nio.file.Path.of(System.getenv("SCROLLFACT_INTERACTION_FOLDER"));
        var saved=json.readTree(folder.resolve("input.json").toFile());
        var passages=new ArrayList<Passage>();
        for(var p:saved.path("passages"))passages.add(new Passage(p.path("id").asText(),"",p.path("text").asText()));
        for(var p:saved.path("comments"))passages.add(new Passage(p.path("id").asText(),"",p.path("text").asText()));
        var input=new EvaluationInput(json.treeToValue(saved.path("document"),DocumentInfo.class),passages,List.of());
        var caller=GeminiCaller.groq();
        var reader=new GeminiPerspectiveReader(System.getenv("GROQ_API_KEY"),"openai/gpt-oss-120b",URI.create("https://api.groq.com/openai/v1/chat/completions"),json,caller);
        var report=json.createObjectNode();long start=System.nanoTime();
        try {
            var opinions=reader.analyze(input,caller.budget());
            report.set("opinions",json.valueToTree(opinions));report.put("opinionMs",(System.nanoTime()-start)/1_000_000);
        }catch(Exception e){report.put("opinionError",e.getMessage());}
        java.nio.file.Files.writeString(folder.resolve("live.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        var request=json.createObjectNode().put("draft",saved.path("comments").get(2).path("text").asText()).put("style",0);request.putArray("previous");
        var sources=request.putArray("sources");
        passages.stream().filter(p->p.id().startsWith("section-")&&p.text().contains("양자")).limit(3).forEach(p->sources.addObject().put("id",p.id()).put("kind","본문").put("text",p.text()));
        start=System.nanoTime();
        try {
            var answer=new ReplyGuardController(json,System.getenv("GROQ_API_KEY"),"openai/gpt-oss-120b").review(request).getBody();
            report.set("reply",answer);report.put("replyMs",(System.nanoTime()-start)/1_000_000);
        }catch(Exception e){report.put("replyError",e.getMessage());}
        java.nio.file.Files.writeString(folder.resolve("live.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        assertFalse(report.has("opinionError"),report.path("opinionError").asText());
        assertFalse(report.has("replyError"),report.path("replyError").asText());
        assertFalse(report.path("reply").path("needed").asBoolean(),"Do not turn counterfactual criticism into a literal factual assertion");
    }
    @Test void allCommentsAreAssignedWithExactQuotesInOneCall() throws Exception {
        var json=new ObjectMapper();var count=new AtomicInteger();var seen=new AtomicReference<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        String output="""
          {"perspectiveGroups":[{"groupId":"a","label":"수업 중 제한 찬성"},{"groupId":"b","label":"쉬는 시간 제한 반대"}],
          "commentAssignments":{"comment-1":{"groupId":"a","reason":"집중을 위해"},"comment-2":{"groupId":"b","reason":"긴급 연락을 위해"},"comment-3":{"groupId":"a","reason":"수업 중 사용 제한에 찬성하는 입장입니다."}}}
          """;
        server.createContext("/",e->{
            count.incrementAndGet();seen.set(json.readTree(e.getRequestBody()));
            byte[] bytes=json.writeValueAsBytes(Map.of("choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",output))),"usage",Map.of("prompt_tokens",100,"completion_tokens",60)));
            e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,3000,15000,1000,0,1_000_000,1),true);
            var input=new EvaluationInput(new DocumentInfo("https://example.org","휴대전화 제한"),List.of(
                new Passage("section-1","p","수업 중 휴대전화 사용 제한을 검토합니다."),
                new Passage("comment-1","c1","집중을 위해 수업 중 제한에 찬성합니다."),
                new Passage("comment-2","c2","긴급 연락을 위해 쉬는 시간 제한에는 반대합니다."),
                new Passage("comment-3","c3","저도 수업 중 제한에 찬성합니다.")),List.of());
            var reader=new GeminiPerspectiveReader("test-key","openai/gpt-oss-120b",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/"),json,caller);
            var result=reader.analyze(input,caller.budget());
            assertEquals(1,count.get());assertEquals(2,result.perspectives().size());
            assertEquals(3,result.perspectives().stream().mapToInt(g->g.entries().size()).sum());
            for(var group:result.perspectives())for(var entry:group.entries())assertTrue(input.passages().stream().anyMatch(p->p.id().equals(entry.blockId())&&p.text().contains(entry.quote())));
            assertEquals(100,result.inputTokens());
            var wire=seen.get().path("messages").toString();
            assertTrue(wire.contains("수업 중 휴대전화 사용 제한을 검토합니다."));
            assertTrue(wire.contains("reader-facing interpretation"));
            assertTrue(result.perspectives().stream().flatMap(g->g.entries().stream()).noneMatch(e->e.reason().contains("이유가 명시되지")));
            assertTrue(seen.get().path("messages").get(0).path("content").asText().contains("B772-OPPOSING"));
            assertTrue(seen.get().path("max_completion_tokens").asInt()<4096);
        }finally {server.stop(0);}
    }
}
