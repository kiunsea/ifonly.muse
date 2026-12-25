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

  @Test
  @DisplayName("should recognize the notice in every language and for every reason")
  void testStoredNotices() {
    for (String reason : new String[] {"echo 응답 비어있음", "echo 미연결", "예기치 않은 오류"}) {
      assertThat(EchoNotePreviewNotice.matches("[stub 폴백 — " + reason + "] 시스템을 통해")).isTrue();
      assertThat(EchoNotePreviewNotice.matches("[stub fallback — " + reason + "] A quiet note"))
          .isTrue();
      assertThat(EchoNotePreviewNotice.matches("[stub フォールバック — " + reason + "] システムから"))
          .isTrue();
    }
  }

  @Test
  @DisplayName("should recognize the notice after leading blank space")
  void testLeadingBlankSpace() {
    assertThat(EchoNotePreviewNotice.matches("\n  [stub 폴백 — echo 미연결] 시스템을 통해")).isTrue();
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
