package com.ifonly.museagent.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for EchoNotePreviewNotice
 *
 * @author if-only
 * @version 0.1.0
 */
@DisplayName("EchoNotePreviewNotice Tests")
class EchoNotePreviewNoticeTest {

  private static final String[] CLOSING_LINES = {
    "— (echo-server 와 연결되지 않아 로컬 stub 으로 표시됐어요. 자격증명 설정 또는 재시도를 확인해주세요.)",
    "— (echo-server not reached; this is a local stub. Configure credentials or retry.)",
    "— (echo-server に接続できないため、これはローカルのスタブ表示です。資格情報の設定や再試行をお願いします。)"
  };

  private static final String[] SERVER_SENTENCES = {
    "당신을 기억하는 어느분께서 당신께 마음을 전합니다. 메세지 원문을 그대로 전하지 못하는 점 양해해주시고, 원문이 궁금하시다면 에코 서비스를 방문해주세요.",
    "Someone who remembers you wishes to pass on a thought. "
        + "We cannot share the full text with you, but if you are curious about the original, "
        + "you are welcome to visit the Echo service.",
    "あなたを覚えているどなたかが、お言葉を託されました。原文そのままをお伝えすることはできませんが、原文をお知りになりたいときは、どうぞEchoサービスをお訪ねください。"
  };

  @Test
  @DisplayName("should recognize the notice in every language and for every reason")
  void testStoredNotices() {
    for (String reason : new String[] {"echo 응답 비어있음", "echo 미연결", "예기치 않은 오류"}) {
      assertThat(EchoNotePreviewNotice.matches("[stub 폴백 — " + reason + "] 시스템을 통해")).isTrue();
      assertThat(EchoNotePreviewNotice.matches("[stub fallback — " + reason + "] A quiet note"))
          .isTrue();
      assertThat(EchoNotePreviewNotice.matches("[stub フォールバック — " + reason + "] システムから")).isTrue();
    }
  }

  @Test
  @DisplayName("should recognize the notice after leading blank space")
  void testLeadingBlankSpace() {
    assertThat(EchoNotePreviewNotice.matches("\n  [stub 폴백 — echo 미연결] 시스템을 통해")).isTrue();
  }

  @Test
  @DisplayName("should recognize the notice by its closing line when the header is gone")
  void testClosingLineWithoutHeader() {
    for (String closing : CLOSING_LINES) {
      assertThat(EchoNotePreviewNotice.matches("잘 지내고 있니\n\n" + closing)).isTrue();
      assertThat(EchoNotePreviewNotice.matches(closing + "\n\n그럼 안녕")).isTrue();
    }
  }

  @Test
  @DisplayName("should recognize the notice when something was written in front of it")
  void testTextInFrontOfHeader() {
    String notice = "[stub 폴백 — echo 미연결] 시스템을 통해 조용한 마음이 도착했어요.\n\n잘 지내고 있니\n\n";

    assertThat(EchoNotePreviewNotice.matches("안녕!\n" + notice + CLOSING_LINES[0])).isTrue();
  }

  @Test
  @DisplayName("should recognize the fixed sentence older servers returned, ignoring outer blanks")
  void testServerSentences() {
    for (String sentence : SERVER_SENTENCES) {
      assertThat(EchoNotePreviewNotice.matches(sentence)).isTrue();
      assertThat(EchoNotePreviewNotice.matches("\n " + sentence + " \n")).isTrue();
    }
  }

  @Test
  @DisplayName("should not block a member who quotes or resembles the fixed sentence")
  void testServerSentenceQuotedOrSimilar() {
    for (String sentence : SERVER_SENTENCES) {
      assertThat(EchoNotePreviewNotice.matches("이런 메일을 받았어: " + sentence)).isFalse();
      assertThat(EchoNotePreviewNotice.matches(sentence + " 보고 싶다.")).isFalse();
      assertThat(EchoNotePreviewNotice.matches(sentence.substring(0, 25))).isFalse();
    }
    assertThat(EchoNotePreviewNotice.matches("당신을 기억하는 어느분께서 당신께 마음을 전합니다.")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("원문이 궁금하시다면 에코 서비스를 방문해주세요.")).isFalse();
  }

  @Test
  @DisplayName("should not block a member who quotes only a part of the closing line")
  void testClosingLineQuotedInPart() {
    assertThat(EchoNotePreviewNotice.matches("화면에 echo-server 와 연결되지 않아 라고 나왔어")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("It said (echo-server not reached), so I waited."))
        .isFalse();
    assertThat(EchoNotePreviewNotice.matches("資格情報の設定や再試行をお願いします。")).isFalse();
  }

  @Test
  @DisplayName("should not take a member's own text for a notice")
  void testSimilarTexts() {
    assertThat(EchoNotePreviewNotice.matches(null)).isFalse();
    assertThat(EchoNotePreviewNotice.matches("")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("시스템을 통해 조용한 마음이 도착했어요.")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("[stub] 이건 내가 붙인 제목이야")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("[stub 폴백 — 우리 이야기] 잘 지내니")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("stub 폴백 — echo 미연결 이라고 떴었어")).isFalse();
    assertThat(EchoNotePreviewNotice.matches("화면에 [stub 폴백 — echo 미연결] 이라고 나왔어")).isFalse();
  }
}
