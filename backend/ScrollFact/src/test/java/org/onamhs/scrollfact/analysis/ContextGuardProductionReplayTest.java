package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Replays existing model answers over loopback HTTP. No new AI calls, quality trial or latency claim. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_CONTEXT_PRODUCTION_REPLAY",matches=".+")
class ContextGuardProductionReplayTest {
    final ObjectMapper json=new ObjectMapper()
        .enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Test void replayExistingAnswersThroughActualProductionReviewer()throws Exception {
        var planPath=Path.of(System.getenv("SCROLLFACT_CONTEXT_PRODUCTION_REPLAY")).toAbsolutePath().normalize();
        var root=planPath.getParent();var plan=read(planPath);
        var data=read(path(root,plan,"case"));var passages=new ArrayList<Passage>();
        for(var passage:data.path("passages"))passages.add(json.treeToValue(passage,Passage.class));
        var input=ReferenceReaderResearch.input(data,passages,json);
        var caseBefore=json.valueToTree(input);
        var expectedReport=read(path(root,plan,"expectedReport"));
        assertTrue(expectedReport.path("cards").isArray(),"Expected report must contain captured final cards");

        var inventoryPlan=plan.path("inventory");var graphPlan=plan.path("graph");var anchorPlan=plan.path("anchor");
        var capturedRequests=List.of(read(path(root,inventoryPlan,"request")),read(path(root,graphPlan,"request")),read(path(root,anchorPlan,"request")));
        var inventoryPath=path(root,inventoryPlan,"providerOutput");
        var graphPath=path(root,graphPlan,"response");var anchorPath=path(root,anchorPlan,"response");
        var inventoryCandidate=read(inventoryPath);
        assertEquals("STOP",inventoryCandidate.path("finishReason").asText(),"Inventory must be an existing complete provider candidate");
        var inventoryAnswer=answer(inventoryCandidate);
        assertTrue(inventoryAnswer.path("inspections").isArray(),"Use the actual provider candidate, not the checked inventory summary");
        var graphText=Files.readString(graphPath);var anchorText=Files.readString(anchorPath);
        assertTrue(json.readTree(graphText).path("resolutions").isArray());
        assertTrue(json.readTree(anchorText).path("rows").isArray());
        // Only wire framing is supplied locally for the two captured answer-JSON files.
        // Their original answer text is unchanged. Do not synthesize usage, latency or a
        // new provider response in any research ledger.
        var candidates=List.of(inventoryCandidate,wireCandidate(graphText),wireCandidate(anchorText));
        var received=new CopyOnWriteArrayList<JsonNode>();
        var serverFailure=new AtomicReference<Throwable>();
        var events=json.createArrayNode();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/offline-captured-answers",exchange->{
            try {
                received.add(json.readTree(exchange.getRequestBody().readAllBytes()));
                int index=received.size()-1;
                if(index>=candidates.size())throw new IllegalStateException("Unexpected extra replay request");
                var envelope=json.createObjectNode();envelope.putArray("candidates").add(candidates.get(index).deepCopy());
                byte[] bytes=json.writeValueAsBytes(envelope);
                exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);
            } catch(Throwable failure) {
                serverFailure.compareAndSet(null,failure);
                byte[] bytes="{\"error\":{\"message\":\"Offline replay failed\"}}".getBytes(StandardCharsets.UTF_8);
                try{exchange.sendResponseHeaders(500,bytes.length);exchange.getResponseBody().write(bytes);}catch(Exception ignored){}
            } finally {exchange.close();}
        });
        server.start();
        ContextGuardReviewer.Outcome outcome;
        int localHttpCalls;
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,3,30000,90000,1000,0,10_000_000,1));
            var budget=caller.budget();
            var endpoint=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/offline-captured-answers");
            var reviewer=new ContextGuardReviewer("offline-replay-only","offline-replay-model",endpoint,json,caller,
                (stage,value)->events.addObject().put("stage",stage)).withConnectionGraphReview();
            outcome=reviewer.review(input,ContextGuard.unavailable(),budget);
            localHttpCalls=budget.calls;
        } finally {server.stop(0);}

        var checks=json.createArrayNode();var names=List.of("inventory","graph","anchor");
        for(int i=0;i<received.size();i++) {
            if(i>=capturedRequests.size())break;
            checks.add(checkRequest(names.get(i),received.get(i),capturedRequests.get(i),input));
        }
        var report=json.valueToTree(outcome.report());
        boolean cardsEqual=expectedReport.path("cards").equals(report.path("cards"));
        var artifact=json.createObjectNode().put("kind","offline_existing_answers_replay")
            .put("liveProviderUsed",false).put("newAiCalls",0).put("newAiSuccessMeasurement",false)
            .put("localHttpRequests",localHttpCalls).put("cardsEqualCapturedResult",cardsEqual)
            .put("performanceInterpretation","Local replay duration is not measured or reported as AI service latency.")
            .put("usageInterpretation","No usage metadata is synthesized. This replay must not enter token or success-rate metrics.")
            .put("wireEnvelopeInterpretation","Inventory uses the captured provider candidate. Graph and anchor use minimal local STOP framing around unchanged captured answer JSON; this is not a new provider response.");
        artifact.set("contextGuard",report);artifact.set("requestChecks",checks);artifact.set("observedRequests",json.valueToTree(received));artifact.set("events",events);
        var provenance=artifact.putObject("capturedAnswerProvenance");
        for(var entry:Map.of("inventory",inventoryPath,"graph",graphPath,"anchor",anchorPath).entrySet())
            provenance.putObject(entry.getKey()).put("file",root.relativize(entry.getValue()).toString()).put("fileSha256",sha(Files.readAllBytes(entry.getValue())));
        if(serverFailure.get()!=null)artifact.put("localServerFailure",serverFailure.get().getClass().getSimpleName());
        var output=path(root,plan,"output");Files.createDirectories(output.getParent());
        Files.writeString(output,json.writerWithDefaultPrettyPrinter().writeValueAsString(artifact));

        assertNull(serverFailure.get(),"Loopback replay server failed");
        assertEquals(3,received.size(),"Production reviewer must call inventory -> graph -> anchor exactly once");
        assertEquals(3,localHttpCalls);assertEquals(caseBefore,json.valueToTree(input));
        for(var check:checks)for(String field:List.of("allFailureLessonsPresent","supplementaryLessonsMatchStage","systemMatchesCaptured",
            "schemaMatchesCaptured","parsedContentsMatchCaptured","allOriginalSourcesPresent","documentContextPreserved","nonThinkingGenerationConfigMatchesCaptured"))
            assertTrue(check.path(field).asBoolean(),check.path("stage").asText()+": "+field);
        assertTrue(cardsEqual,"Actual production cards must exactly equal the previously captured checked cards");
        assertEquals("partial",outcome.report().status());assertEquals("model_review",outcome.report().coverage().method());
        assertTrue(outcome.report().coverage().reviewedSourceIds().isEmpty());
        assertEquals(ContextGuard.sourceIds(input),outcome.report().coverage().unreviewedSourceIds());
        for(String field:List.of("fullSourceCoverageVerified","outsideGraphRelationsReviewed","semanticAccuracyVerified"))
            assertFalse(outcome.report().conditionInventory().path("graphScope").path(field).asBoolean(true));
        assertTrue(outcome.report().cards().size()<=24);
    }

    ObjectNode checkRequest(String stage,JsonNode actual,JsonNode captured,EvaluationInput input)throws Exception {
        var result=json.createObjectNode().put("stage",stage);
        try {result.put("requestSha256",FailureLessons.verifyPayload(json.writeValueAsBytes(actual)));result.put("allFailureLessonsPresent",true);}
        catch(Exception failure){result.put("allFailureLessonsPresent",false).put("failureLessonError",failure.getClass().getSimpleName());}
        String system=actual.at("/systemInstruction/parts/0/text").asText();
        String presentation=ContextGuardAnchorReview.presentationLessons(json);
        boolean hasExtra=system.contains(presentation)&&system.contains(ContextGuardAnchorReview.PRESENTATION_MARKER);
        result.put("supplementaryLessonsMatchStage",stage.equals("anchor")?hasExtra:!system.contains(ContextGuardAnchorReview.PRESENTATION_MARKER));
        result.put("systemMatchesCaptured",actual.path("systemInstruction").equals(captured.path("systemInstruction")));
        var actualSchema=actual.at("/generationConfig/responseJsonSchema");var capturedSchema=captured.at("/generationConfig/responseJsonSchema");
        boolean exactSchema=actualSchema.equals(capturedSchema);
        boolean sameContract=schemaContract(actualSchema).equals(schemaContract(capturedSchema));
        result.put("schemaExactlyMatchesCaptured",exactSchema).put("schemaMatchesCaptured",sameContract);
        result.put("schemaDifferenceLimitedToRequiredOrder",!exactSchema&&sameContract);
        result.put("schemaComparison","Only the order of JSON Schema required field-name arrays is normalized. Names, duplicates, types, constraints and all other arrays remain exact.");
        var differences=result.putArray("schemaRequiredOrderDifferences");requiredOrderDifferences(actualSchema,capturedSchema,"",differences);
        result.put("capturedRequestSha256",sha(json.writeValueAsBytes(captured)));
        var actualBody=json.readTree(actual.at("/contents/0/parts/0/text").asText());
        var capturedBody=json.readTree(captured.at("/contents/0/parts/0/text").asText());
        result.put("parsedContentsMatchCaptured",actualBody.equals(capturedBody));
        var expected=ContextGuardQuoteReferences.sources(input);var observed=new LinkedHashMap<String,String>();boolean duplicate=false;
        for(var passage:actualBody.path("passages"))if(observed.put(passage.path("id").asText(),passage.path("text").asText())!=null)duplicate=true;
        result.put("allOriginalSourcesPresent",!duplicate&&expected.equals(observed));
        result.put("documentContextPreserved",actualBody.path("document").equals(json.valueToTree(input.document()))
            &&actualBody.path("context").equals(json.valueToTree(input.context())));
        // Research explicitly selected MEDIUM; the production default does not claim to
        // replay those runtime settings. Record that difference without altering either
        // payload or mistaking it for identical model execution.
        var a=generationContract(actual.path("generationConfig"));var c=generationContract(captured.path("generationConfig"));
        var actualThinking=a.remove("thinkingConfig");var capturedThinking=c.remove("thinkingConfig");
        result.put("nonThinkingGenerationConfigMatchesCaptured",a.equals(c));
        result.set("actualThinkingConfig",actualThinking==null?NullNode.instance:actualThinking);
        result.set("capturedThinkingConfig",capturedThinking==null?NullNode.instance:capturedThinking);
        result.put("entireRequestSemanticallyIdentical",actualBody.equals(capturedBody)
            &&actual.path("systemInstruction").equals(captured.path("systemInstruction"))
            &&generationContract(actual.path("generationConfig")).equals(generationContract(captured.path("generationConfig"))));
        return result;
    }
    ObjectNode generationContract(JsonNode config) {
        var copy=(ObjectNode)config.deepCopy();
        if(copy.has("responseJsonSchema"))copy.set("responseJsonSchema",schemaContract(copy.path("responseJsonSchema")));
        return copy;
    }
    JsonNode schemaContract(JsonNode schema) {
        if(schema.isObject()) {
            var result=json.createObjectNode();
            schema.fields().forEachRemaining(field->{
                JsonNode value=field.getValue();
                result.set(field.getKey(),field.getKey().equals("required")&&stringArray(value)?sortedNames(value):schemaContract(value));
            });return result;
        }
        if(schema.isArray()){var result=json.createArrayNode();schema.forEach(item->result.add(schemaContract(item)));return result;}
        return schema.deepCopy();
    }
    boolean stringArray(JsonNode values) {
        if(!values.isArray())return false;
        for(var value:values)if(!value.isTextual())return false;
        return true;
    }
    ArrayNode sortedNames(JsonNode values) {
        var names=new ArrayList<String>();values.forEach(value->names.add(value.asText()));Collections.sort(names);
        var result=json.createArrayNode();names.forEach(result::add);return result; // retain duplicates; never turn the list into a set
    }
    void requiredOrderDifferences(JsonNode actual,JsonNode captured,String path,ArrayNode differences) {
        if(actual.isObject()&&captured.isObject()) {
            actual.fields().forEachRemaining(field->{
                String name=field.getKey();JsonNode a=field.getValue(),c=captured.path(name);
                String location=path+"/"+name.replace("~","~0").replace("/","~1");
                if(name.equals("required")&&stringArray(a)&&stringArray(c)&&!a.equals(c)&&sortedNames(a).equals(sortedNames(c))) {
                    var item=differences.addObject().put("path",location);item.set("actual",a.deepCopy());item.set("captured",c.deepCopy());
                } else requiredOrderDifferences(a,c,location,differences);
            });
        } else if(actual.isArray()&&captured.isArray()) {
            for(int i=0;i<Math.min(actual.size(),captured.size());i++)requiredOrderDifferences(actual.get(i),captured.get(i),path+"/"+i,differences);
        }
    }
    @Test void schemaContractAcceptsRequiredOrderButKeepsItsRawDifferenceVisible()throws Exception {
        var actual=json.readTree("{\"type\":\"object\",\"required\":[\"sourceId\",\"startPart\",\"endPart\"],\"properties\":{\"nested\":{\"required\":[\"b\",\"a\"]}}}");
        var captured=json.readTree("{\"properties\":{\"nested\":{\"required\":[\"a\",\"b\"]}},\"required\":[\"endPart\",\"sourceId\",\"startPart\"],\"type\":\"object\"}");
        var before=actual.deepCopy();assertNotEquals(actual,captured);assertEquals(schemaContract(actual),schemaContract(captured));
        var differences=json.createArrayNode();requiredOrderDifferences(actual,captured,"",differences);
        assertEquals(2,differences.size());assertEquals(before,actual);
    }
    @Test void schemaContractStillRejectsRequiredNamesDuplicatesTypesConstraintsAndOtherArrayChanges()throws Exception {
        var original=json.readTree("{\"type\":\"object\",\"required\":[\"a\",\"b\"],\"properties\":{\"a\":{\"type\":\"string\",\"enum\":[\"one\",\"two\"]}},\"additionalProperties\":false}");
        for(String replacement:List.of("[\"a\"]","[\"a\",\"b\",\"c\"]","[\"a\",\"b\",\"b\"]","[\"a\",2]")) {
            var changed=(ObjectNode)original.deepCopy();changed.set("required",json.readTree(replacement));assertNotEquals(schemaContract(original),schemaContract(changed));
        }
        var type=(ObjectNode)original.deepCopy();((ObjectNode)type.at("/properties/a")).put("type","integer");assertNotEquals(schemaContract(original),schemaContract(type));
        var constraint=(ObjectNode)original.deepCopy();constraint.put("additionalProperties",true);assertNotEquals(schemaContract(original),schemaContract(constraint));
        var values=(ObjectNode)original.deepCopy();((ObjectNode)values.at("/properties/a")).putArray("enum").add("two").add("one");assertNotEquals(schemaContract(original),schemaContract(values));
    }
    JsonNode answer(JsonNode candidate)throws Exception {
        var text=new StringBuilder();for(var part:candidate.path("content").path("parts"))
            if(!part.path("thought").asBoolean()&&part.path("text").isTextual())text.append(part.path("text").asText());
        return json.readTree(text.toString());
    }
    ObjectNode wireCandidate(String originalAnswer) {
        var candidate=json.createObjectNode().put("finishReason","STOP");
        candidate.putObject("content").putArray("parts").addObject().put("text",originalAnswer);return candidate;
    }
    JsonNode read(Path file)throws Exception{return json.readTree(Files.readString(file));}
    Path path(Path root,JsonNode node,String field) {
        if(!node.path(field).isTextual()||node.path(field).asText().isBlank())throw new IllegalArgumentException("Missing replay plan path: "+field);
        return root.resolve(node.path(field).asText()).toAbsolutePath().normalize();
    }
    String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
}
