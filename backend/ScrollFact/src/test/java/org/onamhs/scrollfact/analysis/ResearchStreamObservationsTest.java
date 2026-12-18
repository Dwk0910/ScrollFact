package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ResearchStreamObservationsTest {
 final ObjectMapper json=new ObjectMapper();final AtomicLong clock=new AtomicLong(1000);
 @TempDir Path temp;
 ResearchStreamObservations observation(){return new ResearchStreamObservations(1700000,clock::get);}
 ObjectNode task(String status){return json.createObjectNode().put("status",status).put("requestSha256","unchanged-payload-hash").put("model","m")
   .put("streamResponse",true).put("transportMode","streamGenerateContent_sse");}
 GeminiCaller.Attempt attempt(int number,int http,String classification,long elapsed){return new GeminiCaller.Attempt(number,"m",http,classification,elapsed,null,null,null);}
 @Test void firstSnapshotTransportCompletionAndTaskCompletionAreDifferentObservations()throws Exception {
  var stream=observation();stream.begin();clock.addAndGet(5);stream.progress(new AiProgress("requesting",1,2,0));stream.accept("");
  clock.addAndGet(20);stream.accept("{");stream.accept("{");clock.addAndGet(5);stream.accept("{\"rows\":");stream.accept("wrong replacement");
  clock.addAndGet(5);stream.transportCompleted();clock.addAndGet(5);var task=task("context_structurally_validated").put("finishReason","STOP");
  var report=stream.finish(task,List.of(attempt(1,200,"PROTOCOL_RECEIVED",30)),json);
  assertEquals(25,report.path("firstContentMs").asLong());assertEquals(20,report.at("/attempts/0/firstContentMs").asLong());
  assertEquals(35,report.path("transportElapsedMs").asLong());assertEquals(40,report.path("elapsedMs").asLong());
  assertEquals(2,report.path("validSnapshotCount").asInt());assertEquals(1,report.path("duplicateSnapshotCount").asInt());assertEquals(1,report.path("invalidSnapshotCount").asInt());
  assertEquals("{\"rows\":".length(),report.path("lastSnapshotCharacters").asInt());
  assertTrue(report.path("providerGenerationStopped").asBoolean());assertFalse(report.path("rawTextValidated").asBoolean(true));assertFalse(report.path("publishedAsResult").asBoolean(true));
  assertEquals("unchanged-payload-hash",report.path("requestSha256").asText());
 }
 @Test void retryCleanupAndStartResetsDoNotInventExtraAttemptsOrConcatenateText()throws Exception {
  var stream=observation();stream.begin();stream.progress(new AiProgress("requesting",1,2,0));stream.accept("");clock.addAndGet(10);stream.accept("first attempt partial");
  clock.addAndGet(10);stream.accept("");stream.progress(new AiProgress("retry_wait",1,2,0));clock.addAndGet(30);
  stream.progress(new AiProgress("requesting",2,2,0));stream.accept("");clock.addAndGet(20);stream.accept("second attempt answer");stream.transportCompleted();
  var task=task("validated").put("finishReason","STOP");stream.save(temp,"retry",task,List.of(attempt(1,0,"CLIENT_TIMEOUT",20),attempt(2,200,"PROTOCOL_RECEIVED",20)),json);
  var report=task.path("streamObservations");assertEquals(2,report.path("attemptCount").asInt());assertEquals(3,report.path("resetCount").asInt());
  assertEquals(2,report.path("validSnapshotCount").asInt());assertEquals(10,report.path("firstContentMs").asLong());
  assertEquals(20,report.at("/attempts/1/firstContentMs").asLong());assertEquals(2,report.path("partialTextAttempt").asInt());
  assertEquals("CLIENT_TIMEOUT",report.at("/attempts/0/providerClassification").asText());
  String artifact=Files.readString(temp.resolve("retry-stream-partial.txt"));assertTrue(artifact.contains("second attempt answer"));assertFalse(artifact.contains("first attempt partial"));
 }
 @Test void noTextAndTimeoutRemainNullRatherThanZeroLatencyOrSuccessfulCompletion()throws Exception {
  var stream=observation();stream.begin();stream.progress(new AiProgress("requesting",1,1,0));stream.accept("");clock.addAndGet(600);
  var report=stream.finish(task("failed").put("code","gemini_timeout"),List.of(attempt(1,0,"CLIENT_TIMEOUT",600)),json);
  for(String field:List.of("firstContentAt","firstContentMs","firstContentFromCallMs","transportCompletedAt","transportElapsedMs","lastSnapshotCharacters","partialTextAttempt"))assertTrue(report.path(field).isNull(),field);
  assertEquals(0,report.path("validSnapshotCount").asInt());assertFalse(report.path("providerTransportCompleted").asBoolean(true));
  assertEquals(600,report.at("/attempts/0/providerElapsedMs").asLong());assertEquals("CLIENT_TIMEOUT",report.at("/attempts/0/providerClassification").asText());
 }
 @Test void partialAfterErrorIsPreservedAsUnverifiedAndLateCallbacksCannotChangeIt()throws Exception {
  var stream=observation();stream.begin();stream.progress(new AiProgress("requesting",1,2,0));stream.accept("");clock.addAndGet(25);stream.accept("{\"rows\":[");
  clock.addAndGet(10);stream.accept("");clock.addAndGet(20);stream.progress(new AiProgress("requesting",2,2,0));stream.accept("");clock.addAndGet(40);
  var task=task("failed").put("code","gemini_network");var attempts=List.of(attempt(1,0,"NETWORK_ERROR",35),attempt(2,0,"CLIENT_TIMEOUT",40));
  stream.save(temp,"failed",task,attempts,json);var before=task.path("streamObservations").deepCopy();
  clock.addAndGet(100);stream.accept("late invalid update");stream.accept("");stream.progress(new AiProgress("requesting",3,3,0));stream.transportCompleted();
  assertEquals(before,stream.finish(task,attempts,json));
  assertEquals(1,before.path("partialTextAttempt").asInt());assertFalse(before.path("providerTransportCompleted").asBoolean(true));
  assertEquals(0,before.at("/attempts/0/visibleCharactersAfterLastCallback").asInt());assertTrue(before.at("/attempts/1/firstContentMs").isNull());
  String artifact=Files.readString(temp.resolve("failed-stream-partial.txt"));assertTrue(artifact.startsWith("UNVERIFIED STREAM SNAPSHOT"));assertTrue(artifact.contains("{\"rows\":["));assertFalse(artifact.contains("late invalid update"));
  try(var files=Files.list(temp)){assertEquals(2,files.count());}
  assertFalse(Files.exists(temp.resolve("failed-response.json")));assertFalse(Files.exists(temp.resolve("failed-context-report.json")));
 }
 @Test void streamingOptionIsExplicitBooleanAndTaskOverrideIsVisible() {
  var plan=json.createObjectNode();var task=json.createObjectNode();assertFalse(ResearchStreamObservations.enabled(plan,task));
  plan.put("streamResponse",true);assertTrue(ResearchStreamObservations.enabled(plan,task));task.put("streamResponse",false);assertFalse(ResearchStreamObservations.enabled(plan,task));
  task.put("streamResponse","true");assertThrows(IllegalArgumentException.class,()->ResearchStreamObservations.enabled(plan,task));
  task.remove("streamResponse");plan.putNull("streamResponse");assertThrows(IllegalArgumentException.class,()->ResearchStreamObservations.enabled(plan,task));
 }
 @Test void absentProgressIsNotInventedAsAnHttpAttemptAndNoOutputFileIsWritten()throws Exception {
  var stream=observation();stream.accept("");stream.accept("unattributed text");var task=task("failed");stream.save(temp,"none",task,List.of(),json);
  assertEquals(0,task.at("/streamObservations/attemptCount").asInt());assertEquals(2,task.at("/streamObservations/unattributedCallbacks").asInt());
  assertTrue(task.path("streamFirstContentMs").isNull());assertFalse(Files.exists(temp.resolve("none-stream-partial.txt")));
 }
 @Test void tasksCsvExportsStreamingTimesWithoutConflatingNoOutputOrLegacyCalls()throws Exception {
  var stream=observation();stream.begin();stream.progress(new AiProgress("requesting",1,1,0));stream.accept("");clock.addAndGet(10);stream.accept("{");clock.addAndGet(90);stream.transportCompleted();
  var task=task("validated").put("finishReason","STOP");stream.save(temp,"metrics",task,List.of(attempt(1,200,"PROTOCOL_RECEIVED",100)),json);
  var noText=task("failed").putNull("streamFirstContentMs");var legacy=json.createObjectNode().put("model","m").put("status","validated");
  var ledger=json.createArrayNode().add(task).add(noText).add(legacy);var report=json.valueToTree(ResearchMetrics.report(ledger));
  assertEquals(10,report.at("/tasks/0/streamFirstContentMs").asLong());assertEquals(100,report.at("/tasks/0/streamTransportElapsedMs").asLong());
  assertEquals("streamGenerateContent_sse",report.at("/tasks/0/transportMode").asText());
  assertTrue(report.at("/tasks/1/streamFirstContentMs").isNull());assertTrue(report.at("/tasks/2/streamFirstContentMs").isNull());assertTrue(report.at("/tasks/2/streamResponse").isNull());
  ResearchMetrics.write(temp,ledger,json);String csv=Files.readString(temp.resolve("metrics/tasks.csv"));assertTrue(csv.contains("streamFirstContentMs"));assertTrue(csv.contains("transportMode"));
  assertFalse(report.toString().contains("UNVERIFIED STREAM SNAPSHOT"));assertFalse(report.toString().contains("streamObservations"));
 }
}
