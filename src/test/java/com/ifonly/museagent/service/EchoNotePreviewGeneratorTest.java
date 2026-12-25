package com.ifonly.museagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ifonly.museagent.client.EchoServerClient;
import com.ifonly.museagent.exception.EchoServerConnectionException;
import com.ifonly.museagent.service.EchoNotePreviewGenerator.PreviewResult;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for EchoNotePreviewGenerator
 *
 * @author if-only
 * @version 0.1.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EchoNotePreviewGenerator Tests")
class EchoNotePreviewGeneratorTest {

  private static final String ORIGINAL = "잘 지내고 있니";

  @Mock private EchoServerClient echoServerClient;

  private EchoNotePreviewGenerator generator;

  @BeforeEach
  void setUp() {
    generator = new EchoNotePreviewGenerator(echoServerClient);
  }

  @Test
  @DisplayName("should return the echo text on success")
  void testSuccess() {
    when(echoServerClient.generateEchoNotePreview(null, ORIGINAL, "ko"))
        .thenReturn(Map.of("aiGeneratedMessage", "가공된 글"));

    assertThat(generator.generate(ORIGINAL, "ko")).isEqualTo(PreviewResult.success("가공된 글"));
  }

  @Test
  @DisplayName("should report failure without any text when echo is not reachable")
  void testConnectionFailure() {
    when(echoServerClient.generateEchoNotePreview(null, ORIGINAL, "ko"))
        .thenThrow(new EchoServerConnectionException("no connection"));

    assertFailureWithoutText(generator.generate(ORIGINAL, "ko"));
  }

  @Test
  @DisplayName("should report failure without any text when echo returns an empty body")
  void testEmptyResponse() {
    when(echoServerClient.generateEchoNotePreview(null, ORIGINAL, "en"))
        .thenReturn(Map.of("aiGeneratedMessage", " "));

    assertFailureWithoutText(generator.generate(ORIGINAL, "en"));
  }

  @Test
  @DisplayName("should report failure without any text on an unexpected error")
  void testUnexpectedError() {
    when(echoServerClient.generateEchoNotePreview(null, ORIGINAL, "ja"))
        .thenThrow(new RuntimeException("unexpected"));

    assertFailureWithoutText(generator.generate(ORIGINAL, "ja"));
  }

  @Test
  @DisplayName("should report failure when an older server returns its fixed sentence")
  void testFixedServerSentence() {
    when(echoServerClient.generateEchoNotePreview(null, ORIGINAL, "ko"))
        .thenReturn(
            Map.of(
                "aiGeneratedMessage",
                "당신을 기억하는 어느분께서 당신께 마음을 전합니다. 메세지 원문을 그대로 전하지 못하는 점 양해해주시고, "
                    + "원문이 궁금하시다면 에코 서비스를 방문해주세요."));

    assertFailureWithoutText(generator.generate(ORIGINAL, "ko"));
  }

  private void assertFailureWithoutText(PreviewResult result) {
    assertThat(result.failed()).isTrue();
    assertThat(result.text()).isNull();
    assertThat(result.failureReason()).isNotBlank();
  }
}
