package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Replays one already captured complete answer through the actual collector. No external AI. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_INVENTORY_ISOLATION_REPLAY",matches=".+")
class ContextInventoryIsolationReplayTest {
    final ObjectMapper json=new ObjectMapper()
        .enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Test void preserveIndependentReceiptsFromRecordedSourceBindingFailure()throws Exception {
        var planFile=Path.of(System.getenv("SCROLLFACT_INVENTORY_ISOLATION_REPLAY")).toAbsolutePath().normalize();
        var root=planFile.getParent();var plan=read(planFile);
        var casePath=local(root,plan.path("case").asText());var data=read(casePath);
        var passages=new ArrayList<Passage>();for(var p:data.path("passages"))passages.add(json.treeToValue(p,Passage.class));
        var input=ReferenceReaderResearch.input(data,passages,json);
        var capturedRequest=read(local(root,plan.path("request").asText()));
        var providerPath=local(root,plan.path("providerOutput").asText());var candidate=read(providerPath);
        assertEquals("STOP",candidate.path("finishReason").asText(),"Only replay a completed original response");
        var text=new StringBuilder();for(var part:candidate.at("/content/parts"))if(!part.path("thought").asBoolean()&&part.path("text").isTextual())text.append(part.path("text").asText());
        var original=json.readTree(text.toString());
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(original,input,json),"Fixture must reproduce the strict binding failure");
        var received=new ArrayList<JsonNode>();var events=json.createArrayNode();var serverFailure=new AtomicReference<Throwable>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/recorded-answer",exchange->{
            try {
                received.add(json.readTree(exchange.getRequestBody()));
                var envelope=json.createObjectNode();envelope.putArray("candidates").add(candidate.deepCopy());
                byte[] body=json.writeValueAsBytes(envelope);
                exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);
            } catch(Throwable e) {serverFailure.set(e);exchange.sendResponseHeaders(500,-1);}
            finally {exchange.close();}
        });server.start();
        ContextGuardInventoryCollector.Outcome result;
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1_000_000,1));
            result=new ContextGuardInventoryCollector(json,caller).collect(input,"offline-replay","offline-model",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/recorded-answer"),caller.budget(),
                (stage,value)->{if(!stage.equals("context-inventory-provider-output")&&!stage.equals("context-inventory-request"))events.addObject().put("stage",stage).set("value",value.deepCopy());});
        } finally {server.stop(0);}
        assertNull(serverFailure.get());assertEquals(1,received.size());
        var actual=received.get(0);FailureLessons.verifyPayload(json.writeValueAsBytes(actual));
        var requestData=json.readTree(actual.at("/contents/0/parts/0/text").asText());
        var capturedData=json.readTree(capturedRequest.at("/contents/0/parts/0/text").asText());
        // DocumentContext may have new additive empty fields after the historical call.
        // Preserve all actual source texts/IDs and record the remaining request delta.
        assertEquals(capturedData.path("document"),requestData.path("document"));
        assertEquals(capturedData.path("passages"),requestData.path("passages"));
        assertEquals(capturedData.path("inspectionSourceIds"),requestData.path("inspectionSourceIds"));
        assertEquals(capturedRequest.path("systemInstruction"),actual.path("systemInstruction"));
        var inventory=result.inventory();
        assertEquals("inventory_partial",inventory.path("status").asText());
        assertEquals(plan.path("expectedRetainedCandidates").asInt(),inventory.path("candidates").size());
        assertEquals(plan.path("expectedPendingSourceIds"),inventory.path("unreviewedSourceIds"));
        assertEquals("CONTEXT_CONDITION_INVENTORY",result.failureCode());
        assertFalse(inventory.path("collectionIssues").isEmpty());
        var revalidated=ContextInventoryCheckpoint.checked(inventory,input,json);
        assertEquals(inventory.path("candidates"),revalidated.path("candidates"));
        var artifact=json.createObjectNode().put("kind","offline_inventory_isolation_replay")
            .put("newAiCalls",0).put("localHttpRequests",received.size()).put("newQualityMeasurement",false)
            .put("originalStrictValidationFails",true).put("sourcePayloadUnchanged",true)
            .put("wholeRequestDataEqual",capturedData.equals(requestData))
            .put("caseSha256",sha(casePath)).put("providerAnswerSha256",sha(providerPath));
        artifact.set("inventory",inventory);artifact.set("events",events);
        artifact.set("recordedContext",capturedData.path("context"));artifact.set("currentContext",requestData.path("context"));
        var output=local(root,plan.path("output").asText());
        if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite replay evidence");
        Files.writeString(output,json.writerWithDefaultPrettyPrinter().writeValueAsString(artifact));
    }
    JsonNode read(Path path)throws Exception{return json.readTree(Files.readAllBytes(path));}
    Path local(Path root,String value) {var result=root.resolve(value).normalize();if(!result.startsWith(root))throw new IllegalArgumentException("Replay path outside plan directory");return result;}
    String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
}
