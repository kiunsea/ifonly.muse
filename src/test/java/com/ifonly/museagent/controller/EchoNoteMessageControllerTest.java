package com.ifonly.museagent.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifonly.museagent.config.EchoUrlWhitelist;
import com.ifonly.museagent.dto.EchoNoteMessageDto;
import com.ifonly.museagent.exception.EchoNoteActionException;
import com.ifonly.museagent.service.ChangelogVersionService;
import com.ifonly.museagent.service.EchoContinuationExchangeService;
import com.ifonly.museagent.service.EchoCredentialUpdater;
import com.ifonly.museagent.service.EchoNoteMessageService;
import com.ifonly.museagent.service.EchoNotePreviewGenerator.PreviewResult;
import com.ifonly.museagent.service.SecureConfigService;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for EchoNoteMessageController
 *
 * @author if-only
 * @version 0.1.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EchoNoteMessageController Tests")
class EchoNoteMessageControllerTest {

  @Mock private EchoNoteMessageService service;

  @Mock private ChangelogVersionService changelogVersionService;

  @Mock private EchoContinuationExchangeService continuationExchangeService;

  @Mock private SecureConfigService secureConfigService;

  @Mock private EchoCredentialUpdater credentialUpdater;

  @Mock private EchoUrlWhitelist echoUrlWhitelist;

  @InjectMocks private EchoNoteMessageController controller;

  @Test
  @DisplayName("should answer a failed preview as a failure with its reason code")
  void testPreviewFailureResponse() {
    when(service.generatePreview(1L))
        .thenThrow(
            new EchoNoteActionException(
                EchoNoteActionException.Code.PREVIEW_FAILED, "프리뷰를 만들지 못했어요."));

    Map<String, Object> body = controller.generatePreview(1L).getBody();

    assertThat(body)
        .containsEntry("success", false)
        .containsEntry("code", "PREVIEW_FAILED")
        .containsEntry("message", "프리뷰를 만들지 못했어요.")
        .doesNotContainKey("data");
  }

  @Test
  @DisplayName("should not send a code for an ordinary refusal")
  void testOrdinaryRefusalHasNoCode() {
    when(service.generatePreview(1L)).thenThrow(new IllegalStateException("이미 발송된 메시지예요."));

    Map<String, Object> body = controller.generatePreview(1L).getBody();

    assertThat(body).containsEntry("success", false).doesNotContainKey("code");
  }

  @Test
  @DisplayName("should tell the edit window that the stored preview is a notice")
  void testBlockedFlagInResponse() {
    EchoNoteMessageDto message =
        EchoNoteMessageDto.builder()
            .id(1L)
            .originalMessage("잘 지내고 있니")
            .aiGeneratedMessage("[stub 폴백 — echo 미연결] 시스템을 통해 조용한 마음이 도착했어요.")
            .status("DRAFT")
            .build();
    when(service.getById(1L)).thenReturn(message);

    JsonNode data = new ObjectMapper().valueToTree(controller.get(1L).getBody()).get("data");

    assertThat(data.get("blockedByNotice").asBoolean()).isTrue();
    assertThat(data.get("originalMessage").asText()).isEqualTo("잘 지내고 있니");
  }

  @Test
  @DisplayName("should flag a failed inline preview and return no text")
  void testPreviewOnlyFailureResponse() {
    when(service.previewOnly("잘 지내고 있니", "ko")).thenReturn(PreviewResult.failure("echo 미연결"));

    Map<String, Object> body =
        controller.previewOnly(Map.of("originalMessage", "잘 지내고 있니", "locale", "ko")).getBody();

    assertThat(body)
        .containsEntry("failed", true)
        .containsEntry("failureReason", "echo 미연결")
        .containsEntry("preview", null);
  }
}
