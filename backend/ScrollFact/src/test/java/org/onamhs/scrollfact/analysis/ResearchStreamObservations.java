package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.LongSupplier;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Observes unvalidated cumulative text; never parses it into analysis or publishes cards. */
final class ResearchStreamObservations {
 private static final class Attempt {
  final int number;final long startedAt;Long firstContentAt,lastSnapshotAt;int validSnapshots,duplicateSnapshots,invalidSnapshots,resets;
  String current="",lastNonempty="";final List<Long> resetAt=new ArrayList<>();
  Attempt(int number,long startedAt){this.number=number;this.startedAt=startedAt;}
 }
 private final LongSupplier clock;private final long clockOrigin,startedAt;private final List<Attempt> attempts=new ArrayList<>();
 private Attempt current;private Long callStartedAt,firstContentAt,transportCompletedAt;private int unattributedCallbacks;
 private boolean closed;private ObjectNode finished;
 ResearchStreamObservations(long startedAt,LongSupplier monotonicMillis){this.startedAt=startedAt;this.clock=monotonicMillis;this.clockOrigin=clock.getAsLong();}
 static ResearchStreamObservations start(long startedAt){return new ResearchStreamObservations(startedAt,()->System.nanoTime()/1_000_000L);}
 static boolean enabled(JsonNode plan,JsonNode task) {
  for(var config:List.of(plan,task))if(config.has("streamResponse")&&!config.path("streamResponse").isBoolean())throw new IllegalArgumentException("streamResponse must be a boolean");
  return task.has("streamResponse")?task.path("streamResponse").asBoolean():plan.path("streamResponse").asBoolean(false);
 }
 private long now(){return startedAt+Math.max(0,clock.getAsLong()-clockOrigin);}
 synchronized void begin(){if(!closed&&callStartedAt==null)callStartedAt=now();}
 synchronized void progress(AiProgress progress) {
  if(closed||!progress.stage().equals("requesting"))return;
  if(progress.attempt()<1||(current!=null&&progress.attempt()<=current.number))return;
  current=new Attempt(progress.attempt(),now());attempts.add(current);
 }
 synchronized void accept(String snapshot) {
  if(closed)return;
  if(current==null||snapshot==null){unattributedCallbacks++;return;}
  if(snapshot.isEmpty()) {current.resets++;current.resetAt.add(now());current.current="";return;}
  if(snapshot.equals(current.current)){current.duplicateSnapshots++;return;}
  if(!snapshot.startsWith(current.current)){current.invalidSnapshots++;return;}
  long at=now();if(firstContentAt==null)firstContentAt=at;if(current.firstContentAt==null)current.firstContentAt=at;
  current.current=snapshot;current.lastNonempty=snapshot;current.lastSnapshotAt=at;current.validSnapshots++;
 }
 synchronized void transportCompleted(){if(!closed&&transportCompletedAt==null)transportCompletedAt=now();}
 synchronized ObjectNode finish(ObjectNode task,List<GeminiCaller.Attempt> providerAttempts,ObjectMapper mapper) {
  if(finished!=null)return finished.deepCopy();closed=true;long ended=now();
  var report=mapper.createObjectNode().put("schemaVersion","1.0").put("transportMode","streamGenerateContent_sse")
    .put("rawTextValidated",false).put("publishedAsResult",false).put("taskStartedAt",startedAt).put("taskFinishedAt",ended);
  report.set("requestSha256",task.path("requestSha256").deepCopy());report.put("taskStatus",task.path("status").asText("unknown"));
  report.put("providerFinishReason",task.path("finishReason").asText("unknown"));
  report.put("providerTransportCompleted",transportCompletedAt!=null);
  report.put("providerGenerationStopped",transportCompletedAt!=null&&task.path("finishReason").asText().equals("STOP"));
  report.put("finalTaskCode",task.path("code").asText(""));
  value(report,"callStartedAt",callStartedAt);value(report,"firstContentAt",firstContentAt);
  value(report,"firstContentMs",firstContentAt==null?null:firstContentAt-startedAt);
  value(report,"firstContentFromCallMs",firstContentAt==null||callStartedAt==null?null:firstContentAt-callStartedAt);
  value(report,"transportCompletedAt",transportCompletedAt);
  value(report,"transportElapsedMs",transportCompletedAt==null||callStartedAt==null?null:transportCompletedAt-callStartedAt);
  report.put("elapsedMs",ended-startedAt).put("unattributedCallbacks",unattributedCallbacks);
  var byNumber=new HashMap<Integer,GeminiCaller.Attempt>();providerAttempts.forEach(a->byNumber.put(a.number(),a));
  var rows=report.putArray("attempts");int snapshots=0,resets=0,invalid=0,duplicates=0;Attempt lastText=null;
  for(var attempt:attempts){
   snapshots+=attempt.validSnapshots;resets+=attempt.resets;invalid+=attempt.invalidSnapshots;duplicates+=attempt.duplicateSnapshots;
   if(!attempt.lastNonempty.isEmpty())lastText=attempt;
   var row=rows.addObject().put("number",attempt.number).put("startedAt",attempt.startedAt);
   value(row,"firstContentAt",attempt.firstContentAt);value(row,"firstContentMs",attempt.firstContentAt==null?null:attempt.firstContentAt-attempt.startedAt);
   value(row,"lastSnapshotAt",attempt.lastSnapshotAt);value(row,"lastSnapshotCharacters",attempt.lastNonempty.isEmpty()?null:(long)attempt.lastNonempty.length());
   row.put("visibleCharactersAfterLastCallback",attempt.current.length()).put("validSnapshotCount",attempt.validSnapshots).put("duplicateSnapshotCount",attempt.duplicateSnapshots)
     .put("invalidSnapshotCount",attempt.invalidSnapshots).put("resetCount",attempt.resets).set("resetAt",mapper.valueToTree(attempt.resetAt));
   var provider=byNumber.get(attempt.number);
   if(provider==null){row.putNull("providerElapsedMs").putNull("providerHttp").putNull("providerClassification");}
   else row.put("providerElapsedMs",provider.elapsedMs()).put("providerHttp",provider.http()).put("providerClassification",provider.classification());
  }
  report.put("attemptCount",attempts.size()).put("validSnapshotCount",snapshots).put("resetCount",resets).put("invalidSnapshotCount",invalid).put("duplicateSnapshotCount",duplicates);
  value(report,"lastSnapshotCharacters",lastText==null?null:(long)lastText.lastNonempty.length());value(report,"partialTextAttempt",lastText==null?null:(long)lastText.number);
  report.put("observationScope","Answer-text callback timings; not first network byte, not validated UI output. Provider attempt duration and HTTP/classification remain separate.");
  finished=report;return report.deepCopy();
 }
 synchronized void save(Path root,String label,ObjectNode task,List<GeminiCaller.Attempt> providerAttempts,ObjectMapper mapper)throws Exception {
  var report=finish(task,providerAttempts,mapper);task.set("streamObservations",report);
  for(String field:List.of("firstContentAt","firstContentMs","firstContentFromCallMs","transportCompletedAt","transportElapsedMs","attemptCount","validSnapshotCount","resetCount","lastSnapshotCharacters","partialTextAttempt")){
   String key="stream"+Character.toUpperCase(field.charAt(0))+field.substring(1);task.set(key,report.path(field).deepCopy());
  }
  task.set("streamCompletedAt",report.path("taskFinishedAt").deepCopy());task.set("streamElapsedMs",report.path("elapsedMs").deepCopy());
  Files.writeString(root.resolve(label+"-stream-observations.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(report));
  // Only one final raw snapshot is saved. No cumulative-snapshot file amplification.
  Attempt last=null;for(var attempt:attempts)if(!attempt.lastNonempty.isEmpty())last=attempt;
  if(last!=null)Files.writeString(root.resolve(label+"-stream-partial.txt"),
   "UNVERIFIED STREAM SNAPSHOT — NOT A FINAL ANALYSIS OR CARD\n"+
   "미검증 관찰용 텍스트입니다. 실패·재시도 도중의 미완성 응답일 수 있으며 최종 결과로 사용하지 않습니다.\n"+
   "attempt="+last.number+"; taskStatus="+task.path("status").asText()+"; providerFinishReason="+task.path("finishReason").asText("unknown")+"\n\n"+last.lastNonempty);
 }
 private static void value(ObjectNode node,String key,Long value){if(value==null)node.putNull(key);else node.put(key,value);}
}
