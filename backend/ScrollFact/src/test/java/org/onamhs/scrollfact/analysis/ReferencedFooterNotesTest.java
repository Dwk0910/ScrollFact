package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
class ReferencedFooterNotesTest {
 private final HtmlParser parser=new HtmlParser();
 @Test void reciprocalNoteIsRetainedWithoutFooterNavigationAndStaysLinked() {
  var page=parser.parseOriginal("<main><p>조건 안내<a id='r' href='#n'>각주</a></p><footer><p>푸터 홍보</p><nav>사이트 메뉴</nav><article id='n'><a href='#r'>돌아가기</a>제공된 정보만 기재합니다.<ul><li>다른 버전은 다릅니다.</li></ul></article><article id='unrelated'>관계 없는 안내</article></footer></main>","https://example.org");
  assertThat(page.passages()).extracting(p->p.text()).containsExactly("조건 안내각주","돌아가기제공된 정보만 기재합니다.","다른 버전은 다릅니다.");
  assertThat(page.context().references()).anySatisfy(r->{assertThat(r.sourceId()).isEqualTo("section-1");assertThat(r.targetSourceIds()).containsExactly("section-2","section-3");});
 }
 @Test void explicitNoteRoleAllowsNoteWithoutBacklinkAndEncodedId() {
  var page=parser.parseOriginal("<article><p>해설<a role='doc-noteref' href='#n%3A1'>1</a></p><footer><div id='n:1'><p>예외 내용</p><p>추가 조건</p></div></footer></article>","https://example.org");
  assertThat(page.passages()).extracting(p->p.text()).containsExactly("해설1","예외 내용","추가 조건");
 }
 @Test void unmarkedFooterLinkAndHiddenOrDuplicateTargetsAreNotImported() {
  var page=parser.parseOriginal("<main><p>본문<a href='#ordinary'>링크</a><a id='r' href='#dup'>2</a><a role='doc-noteref' href='#hidden'>3</a></p><footer><p id='ordinary'>사이트 연락처</p><p id='dup'><a href='#r'>뒤로</a>첫 항목</p><p id='dup'>중복 ID</p><p id='hidden' hidden>숨긴 각주</p></footer></main>","https://example.org");
  assertThat(page.passages()).hasSize(1);assertThat(page.context().references()).isEmpty();
 }
 @Test void siteFooterOutsideReadingRegionAndNestedMenusRemainExcluded() {
  var page=parser.parseOriginal("<main><p>본문<a id='r' href='#outside'>1</a><a role='doc-noteref' href='#inside'>2</a></p><footer><div id='inside'>각주<nav>각주 안의 메뉴</nav><p>설명</p></div></footer></main><footer><p id='outside'><a href='#r'>돌아가기</a>사이트 푸터</p></footer>","https://example.org");
  assertThat(page.passages()).extracting(p->p.text()).containsExactly("본문12","각주","설명");
 }
}
