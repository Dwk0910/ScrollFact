package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="SCROLLFACT_INVENTORY_RANGE_REPLAY",matches=".+")
class ContextInventoryRangeReplayTest {
    @Test void replayCapturedRangesThroughActualCollector()throws Exception {
        var json=new ObjectMapper();var planPath=Path.of(System.getenv("SCROLLFACT_INVENTORY_RANGE_REPLAY")).toAbsolutePath();
        var root=planPath.getParent();var plan=json.readTree(Files.readString(planPath));
        var data=json.readTree(Files.readString(root.resolve(plan.path("case").asText())));
        var input=ReferenceReaderResearch.input(data,ResearchPassages.read(data,json),json);
        var checkpoint=json.readTree(Files.readString(root.resolve(plan.path("checkpoint").asText())));
        var answer=json.readTree(Files.readString(root.resolve(plan.path("providerOutput").asText())));
        var captured=json.readTree(Files.readString(root.resolve(plan.path("request").asText())));
        assertEquals("STOP",answer.path("finishReason").asText());
        var requests=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/replay",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            byte[] bytes=json.writeValueAsBytes(Map.of("candidates",List.of(answer)));
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var result=new ContextGuardInventoryCollector(json,caller).collect(input,"offline","offline-model",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/replay"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,requests.size());
            assertEquals(captured.path("systemInstruction"),requests.get(0).path("systemInstruction"));
            assertEquals(captured.path("generationConfig"),requests.get(0).path("generationConfig"));
            assertEquals(json.readTree(captured.at("/contents/0/parts/0/text").asText()),json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText()));
            FailureLessons.verifyPayload(json.writeValueAsBytes(requests.get(0)));
            assertEquals(plan.path("expectedPending").asInt(),result.inventory().path("unreviewedSourceIds").size());
            assertEquals(plan.path("expectedCandidates").asInt(),result.inventory().path("candidates").size());
            assertNull(result.failureCode());
            ContextInventoryCheckpoint.checked(result.inventory(),input,json);
            var output=root.resolve(plan.path("output").asText());
            if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite replay evidence");
            Files.writeString(output,json.writerWithDefaultPrettyPrinter().writeValueAsString(result.inventory()));
        } finally {server.stop(0);}
    }
}
