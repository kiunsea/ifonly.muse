package com.ifonly.museagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ifonly.museagent.client.EchoErrorMapper;
import com.ifonly.museagent.client.EchoServerClient;
import com.ifonly.museagent.dao.EchoNoteMessageDao;
import com.ifonly.museagent.dto.EchoNoteMessageDto;
import com.ifonly.museagent.exception.EchoNoteActionException;
import com.ifonly.museagent.exception.EchoNoteActionException.Code;
import com.ifonly.museagent.exception.EchoServerConnectionException;
import com.ifonly.museagent.util.RecipientHashUtil;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for EchoNoteMessageService
 *
 * @author if-only
 * @version 0.1.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EchoNoteMessageService Tests")
class EchoNoteMessageServiceTest {

  private static final Long ID = 1L;
  private static final String ORIGINAL = "잘 지내고 있니";
  private static final String GOOD_TEXT = "가공된 글";
  private static final String NOTICE_TEXT =
      "[stub 폴백 — echo 미연결] 시스템을 통해 조용한 마음이 도착했어요.\n\n" + ORIGINAL;
  private static final String NOTICE_WITHOUT_HEADER =
      ORIGINAL + "\n\n— (echo-server 와 연결되지 않아 로컬 stub 으로 표시됐어요. 자격증명 설정 또는 재시도를 확인해주세요.)";
  private static final String SERVER_SENTENCE =
      "당신을 기억하는 어느분께서 당신께 마음을 전합니다. 메세지 원문을 그대로 전하지 못하는 점 양해해주시고, 원문이 궁금하시다면 에코 서비스를 방문해주세요.";
  private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 9, 1, 10, 30);

  @Mock private EchoNoteMessageDao dao;

  @Mock private EchoServerClient echoServerClient;

  @Mock private EchoErrorMapper echoErrorMapper;

  private EchoNoteMessageService service;

  @BeforeEach
  void setUp() {
    service =
        new EchoNoteMessageService(
            dao,
            new EchoNotePreviewGenerator(echoServerClient),
            echoServerClient,
            echoErrorMapper,
            new RecipientHashUtil(""));
    lenient().when(dao.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  @DisplayName("should store nothing when the first preview fails")
  void testPreviewFailureWithoutEarlierText() {
    EchoNoteMessageDto message = stored("DRAFT", null, null);
    echoPreviewFails();

    assertBlocked(() -> service.generatePreview(ID), Code.PREVIEW_FAILED);

    assertThat(message.getAiGeneratedMessage()).isNull();
    verify(dao, never()).update(any());
  }

  @Test
  @DisplayName("should keep the earlier text when a later preview fails")
  void testPreviewFailureWithEarlierText() {
    EchoNoteMessageDto message = stored("DRAFT", GOOD_TEXT, null);
    echoPreviewFails();

    assertBlocked(() -> service.generatePreview(ID), Code.PREVIEW_FAILED);

    assertThat(message.getAiGeneratedMessage()).isEqualTo(GOOD_TEXT);
    verify(dao, never()).update(any());
  }

  @Test
  @DisplayName("should keep a finalized message as it was when a later preview fails")
  void testPreviewFailureOnFinalizedMessage() {
    EchoNoteMessageDto message = stored("READY", GOOD_TEXT, SCHEDULED_AT);
    echoPreviewFails();

    assertBlocked(() -> service.generatePreview(ID), Code.PREVIEW_FAILED);

    assertThat(message.getAiGeneratedMessage()).isEqualTo(GOOD_TEXT);
    assertThat(message.getStatus()).isEqualTo("READY");
    assertThat(message.getScheduledAt()).isEqualTo(SCHEDULED_AT);
    verify(dao, never()).update(any());
  }

  @Test
  @DisplayName("should store the preview text on success")
  void testPreviewSuccess() {
    EchoNoteMessageDto message = stored("DRAFT", null, null);
    echoPreviewReturns(GOOD_TEXT);

    EchoNoteMessageDto updated = service.generatePreview(ID);

    assertThat(updated.getAiGeneratedMessage()).isEqualTo(GOOD_TEXT);
    verify(dao).update(message);
  }

  @Test
  @DisplayName("should save, edit and finalize a message without echo")
  void testFlowWithoutEcho() {
    when(dao.save(any()))
        .thenAnswer(
            invocation -> {
              EchoNoteMessageDto dto = invocation.getArgument(0);
              dto.setId(ID);
              return dto;
            });
    EchoNoteMessageDto created = service.create("someone@example.com", ORIGINAL, "ko");
    when(dao.findById(ID)).thenReturn(Optional.of(created));

    service.update(ID, null, null, "직접 다듬은 글");
    EchoNoteMessageDto finalized = service.finalizeMessage(ID);

    assertThat(finalized.getStatus()).isEqualTo("READY");
    assertThat(finalized.getScheduledAt()).isAfter(LocalDateTime.now());
    assertThat(finalized.getOriginalMessage()).isEqualTo(ORIGINAL);
    assertThat(finalized.getAiGeneratedMessage()).isEqualTo("직접 다듬은 글");
    verifyNoInteractions(echoServerClient);
  }

  @Test
  @DisplayName("should refuse to finalize a stored notice and leave the message as it was")
  void testFinalizeBlocksStoredNotice() {
    EchoNoteMessageDto message = stored("DRAFT", NOTICE_TEXT, null);

    assertBlocked(() -> service.finalizeMessage(ID), Code.STORED_NOTICE);

    assertUnchanged(message, "DRAFT", null);
  }

  @Test
  @DisplayName("should refuse to send a stored notice and leave the message as it was")
  void testSendBlocksStoredNotice() {
    EchoNoteMessageDto message = stored("READY", NOTICE_TEXT, SCHEDULED_AT);

    assertBlocked(() -> service.sendViaEcho(ID), Code.STORED_NOTICE);

    assertUnchanged(message, "READY", SCHEDULED_AT);
    verifyNoInteractions(echoServerClient);
  }

  @Test
  @DisplayName("should refuse a notice whose header was removed and an older server's sentence")
  void testBlocksRemnantsAndServerSentence() {
    for (String text : new String[] {NOTICE_WITHOUT_HEADER, SERVER_SENTENCE}) {
      EchoNoteMessageDto draft = stored("DRAFT", text, null);
      assertBlocked(() -> service.finalizeMessage(ID), Code.STORED_NOTICE);
      assertUnchanged(draft, text, "DRAFT", null);

      EchoNoteMessageDto ready = stored("READY", text, SCHEDULED_AT);
      assertBlocked(() -> service.sendViaEcho(ID), Code.STORED_NOTICE);
      assertUnchanged(ready, text, "READY", SCHEDULED_AT);
    }
    verifyNoInteractions(echoServerClient);
  }

  @Test
  @DisplayName("should keep the earlier text when an older server returns its fixed sentence")
  void testFixedServerSentenceIsNotStored() {
    EchoNoteMessageDto message = stored("READY", GOOD_TEXT, SCHEDULED_AT);
    echoPreviewReturns(SERVER_SENTENCE);

    assertBlocked(() -> service.generatePreview(ID), Code.PREVIEW_FAILED);

    assertUnchanged(message, GOOD_TEXT, "READY", SCHEDULED_AT);
  }

  @Test
  @DisplayName("should hold a due stored notice as a draft and keep both texts")
  void testHoldStoredNotice() {
    EchoNoteMessageDto message = stored("READY", NOTICE_TEXT, SCHEDULED_AT);

    service.holdBlockedByNotice(ID);

    assertThat(message.getStatus()).isEqualTo("DRAFT");
    assertThat(message.isHeldFromSending()).isTrue();
    assertThat(message.getOriginalMessage()).isEqualTo(ORIGINAL);
    assertThat(message.getAiGeneratedMessage()).isEqualTo(NOTICE_TEXT);
    verify(dao).update(message);
    verifyNoInteractions(echoServerClient);
  }

  @Test
  @DisplayName("should not hold a message that was repaired in the meantime")
  void testHoldSkipsRepairedMessage() {
    EchoNoteMessageDto message = stored("READY", GOOD_TEXT, SCHEDULED_AT);

    service.holdBlockedByNotice(ID);

    assertUnchanged(message, GOOD_TEXT, "READY", SCHEDULED_AT);
  }

  @Test
  @DisplayName("should let a held message be finalized and sent after a new preview")
  void testRecoverByNewPreview() {
    EchoNoteMessageDto message = stored("READY", NOTICE_TEXT, SCHEDULED_AT);
    service.holdBlockedByNotice(ID);
    echoPreviewReturns(GOOD_TEXT);
    when(echoServerClient.sendEchoNote("someone@example.com", GOOD_TEXT, "ko"))
        .thenReturn(Map.of("status", "sent"));

    service.generatePreview(ID);
    assertThat(message.isBlockedByNotice()).isFalse();
    assertThat(message.isHeldFromSending()).isTrue();

    service.finalizeMessage(ID);
    assertThat(message.isHeldFromSending()).isFalse();
    assertThat(message.getScheduledAt()).isAfter(LocalDateTime.now());

    service.sendViaEcho(ID);
    assertThat(message.getStatus()).isEqualTo("SENT");
  }

  @Test
  @DisplayName("should clear the schedule when a member reverts, so it is not taken for a held one")
  void testRevertClearsSchedule() {
    EchoNoteMessageDto message = stored("READY", GOOD_TEXT, SCHEDULED_AT);

    service.revertToDraft(ID);

    assertThat(message.getStatus()).isEqualTo("DRAFT");
    assertThat(message.getScheduledAt()).isNull();
    assertThat(message.isHeldFromSending()).isFalse();
    verify(dao).update(message);
  }

  @Test
  @DisplayName("should let a stored notice be replaced by hand and finalized without echo")
  void testRecoverByEditing() {
    EchoNoteMessageDto message = stored("DRAFT", NOTICE_TEXT, null);

    service.update(ID, null, null, "직접 쓴 글");
    service.finalizeMessage(ID);

    assertThat(message.getStatus()).isEqualTo("READY");
    assertThat(message.getAiGeneratedMessage()).isEqualTo("직접 쓴 글");
    assertThat(message.getOriginalMessage()).isEqualTo(ORIGINAL);
    verifyNoInteractions(echoServerClient);
  }

  @Test
  @DisplayName("should finalize a member's own text that merely resembles the notice")
  void testSimilarTextIsNotBlocked() {
    stored("DRAFT", "[stub] 이건 내가 붙인 제목이야", null);

    assertThat(service.finalizeMessage(ID).getStatus()).isEqualTo("READY");
  }

  // ---------------------------------------------------------------------------
  // 헬퍼
  // ---------------------------------------------------------------------------

  private EchoNoteMessageDto stored(String status, String text, LocalDateTime scheduledAt) {
    EchoNoteMessageDto message =
        EchoNoteMessageDto.builder()
            .id(ID)
            .recipientEmail("someone@example.com")
            .originalMessage(ORIGINAL)
            .aiGeneratedMessage(text)
            .locale("ko")
            .status(status)
            .scheduledAt(scheduledAt)
            .build();
    when(dao.findById(ID)).thenReturn(Optional.of(message));
    return message;
  }

  private void echoPreviewFails() {
    when(echoServerClient.generateEchoNotePreview(isNull(), anyString(), anyString()))
        .thenThrow(new EchoServerConnectionException("no connection"));
  }

  private void echoPreviewReturns(String text) {
    when(echoServerClient.generateEchoNotePreview(isNull(), anyString(), anyString()))
        .thenReturn(Map.of("aiGeneratedMessage", text));
  }

  private void assertUnchanged(
      EchoNoteMessageDto message, String status, LocalDateTime scheduledAt) {
    assertUnchanged(message, NOTICE_TEXT, status, scheduledAt);
  }

  private void assertUnchanged(
      EchoNoteMessageDto message, String text, String status, LocalDateTime scheduledAt) {
    assertThat(message.getOriginalMessage()).isEqualTo(ORIGINAL);
    assertThat(message.getAiGeneratedMessage()).isEqualTo(text);
    assertThat(message.getStatus()).isEqualTo(status);
    assertThat(message.getScheduledAt()).isEqualTo(scheduledAt);
    verify(dao, never()).update(any());
  }

  private void assertBlocked(Runnable action, Code code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            EchoNoteActionException.class, e -> assertThat(e.getCode()).isEqualTo(code));
  }
}
