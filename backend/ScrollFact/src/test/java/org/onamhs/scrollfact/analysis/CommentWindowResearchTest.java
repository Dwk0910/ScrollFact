package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class CommentWindowResearchTest {
    @Test void keepsEveryCharacterAndDoesNotBreakAnOversizedParagraph() {
        String source = "앞부분\r\n\r\n조건과 예외가 함께 있는 긴 문단\n\n끝😀";
        var windows = CommentWindowResearch.split(source, 8);
        assertThat(windows).hasSize(3);
        assertThat(windows.stream().map(CommentWindowResearch.Window::text).reduce("", String::concat)).isEqualTo(source);
        int cursor=0;
        for(var window:windows) {
            assertThat(window.start()).isEqualTo(cursor);
            assertThat(source.substring(window.start(),window.end())).isEqualTo(window.text());
            cursor=window.end();
        }
        assertThat(cursor).isEqualTo(source.length());
        assertThat(CommentWindowResearch.split("한 문단",1)).hasSize(1);
        assertThat(CommentWindowResearch.split("",8)).isEmpty();
    }
}
