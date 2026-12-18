package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SourceReferenceContextTest {
 @Test void listMarkersLinkOnlyUniqueLocalNotesWithExactSymbol() {
  var page=new HtmlParser().parseOriginal("<article><h2>Sharing</h2><ol><li>Enter Member* address.</li><li>Select Editor** access.</li></ol><figure><img src='/x.png'></figure><p>*Members only.</p><p>**Editors cannot rename.</p><h2>Other</h2><p>*Unrelated note.</p></article>","https://example.org");
  assertEquals(2,page.context().references().size());
  assertEquals(List.of("section-3"),page.context().references().get(0).targetSourceIds());
  assertEquals(List.of("section-4"),page.context().references().get(1).targetSourceIds());
  assertEquals("section-2",page.context().references().get(1).sourceId());
 }
 @Test void punctuationAndSpacedNoteDoNotBreakAuthorReadingPaths() {
  for(String marker:List.of("*","**","†","‡")) {
   var page=new HtmlParser().parseOriginal("<article><ol><li>좋아요 20개를 받아야 합니다."+marker+"</li><li>다른 요건입니다.</li></ol><p>"+marker+" 서로 다른 사람과 날짜에서 받은 좋아요여야 합니다.</p></article>","https://unseen.example");
   assertEquals(1,page.context().references().size());
   var ref=page.context().references().get(0);assertEquals("section-1",ref.sourceId());
   assertEquals(List.of("section-3"),ref.targetSourceIds());assertEquals(marker,ref.label());
   assertTrue(page.passages().get(0).text().endsWith(marker));
  }
 }
 @Test void codeGlobsAndAmbiguousSpacedNotesNeverBecomeAuthorReferences() {
  for(String html:List.of(
   "<ol><li>Use <code>logs.*</code></li></ol><p>* All logs are temporary.</p>",
   "<ol><li>Some rule.*</li></ol><p>* First note.</p><p>* Second note.</p>",
   "<ol><li>Some rule.*</li></ol><h2>Another context</h2><p>* Unrelated note.</p>",
   "<ol><li>Some rule.*</li></ol><p>* Emphasized text*</p>"))
   assertTrue(new HtmlParser().parseOriginal("<article>"+html+"</article>","https://unseen.example").context().references().isEmpty(),html);
 }
 @Test void repeatedNotesNewListsAndLiteralEmphasisDoNotCreateGuessedReferences() {
  for(String html:List.of(
   "<ol><li>Member* address.</li></ol><p>*First.</p><p>*Second.</p>",
   "<ol><li>Member* address.</li></ol><h2>Different section</h2><p>*Other.</p>",
   "<ol><li>Member* address.</li></ol><ol><li>New context</li></ol><p>*Other.</p>",
   "<ol><li>Select **Editor** access.</li></ol><p>**Editors cannot rename.</p>",
   "<ol><li>Editor** access.</li></ol><p>**Bold text**</p>",
   "<ol><li>Member* address.</li></ol><p hidden>*Hidden.</p>"))
   assertTrue(new HtmlParser().parseOriginal("<article>"+html+"</article>","https://example.org").context().references().isEmpty(),html);
 }
 @Test void distantFootnoteAndAllItsParagraphsStayLinkedWithoutBacklink() {
  var page=new HtmlParser().parseOriginal("<article><p>기능 설명<sup><a href='#n%3A1'>1</a></sup></p><p>다른 주제</p><ol><li id='n:1'><p>중요한 예외</p><p>추가 조건<a href='#start' role='doc-backlink'>돌아가기</a></p></li></ol></article>","https://example.org");
  var refs=page.context().references();assertEquals(1,refs.size());assertEquals("section-1",refs.get(0).sourceId());assertEquals(List.of("section-3","section-4"),refs.get(0).targetSourceIds());
  assertTrue(page.context().forSourceIds(Set.of("section-1","section-3")).references().isEmpty());
  assertEquals(refs,page.context().forSourceIds(Set.of("section-1","section-3","section-4")).references());
 }
 @Test void ambiguousHiddenAndExternalTargetsNeverBecomeLocalEvidence() {
  var page=new HtmlParser().parseOriginal("<article><p>설명<a href='#dup'>1</a><a href='#hidden'>2</a><a href='https://other.org/#n'>3</a></p><p id='dup'>첫 번째</p><p id='dup'>두 번째</p><p id='hidden' hidden>숨김</p><p id='n'>무관</p></article>","https://example.org");
  assertTrue(page.context().references().isEmpty());
 }
 @Test void nestedReplyReferenceBelongsOnlyToItsAuthor() {
  var page=new HtmlParser().parseOriginal("<article><p id='note'>주장의 조건입니다.</p></article><div data-comment-id='a'><div data-comment-body>부모 의견<div data-comment-id='b'><div data-comment-body>자식 의견<a href='#note'>근거</a></div></div></div></div>","https://example.org");
  var refs=page.context().references();assertEquals(1,refs.size());assertEquals("comment-2",refs.get(0).sourceId());assertEquals(List.of("section-1"),refs.get(0).targetSourceIds());
 }
}
