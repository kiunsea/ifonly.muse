package com.ifonly.museagent.scheduler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ifonly.museagent.dao.EchoNoteMessageDao;
import com.ifonly.museagent.dto.EchoNoteMessageDto;
import com.ifonly.museagent.service.EchoNoteMessageService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for EchoNoteAutoSendScheduler
 *
 * @author if-only
 * @version 0.1.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EchoNoteAutoSendScheduler Tests")
class EchoNoteAutoSendSchedulerTest {

  @Mock private EchoNoteMessageDao dao;

  @Mock private EchoNoteMessageService messageService;

  private EchoNoteAutoSendScheduler scheduler;

  @BeforeEach
  void setUp() {
    scheduler = new EchoNoteAutoSendScheduler(dao, messageService);
  }

  @Test
  @DisplayName("should hold a stored notice instead of sending it, and still send the others")
  void testStoredNoticeIsHeld() {
    when(dao.findReadyDueForSending(any()))
        .thenReturn(
            List.of(due(1L, "[stub 폴백 — echo 미연결] 시스템을 통해 조용한 마음이 도착했어요."), due(2L, "가공된 글")));

    scheduler.runHourly();

    verify(messageService).holdBlockedByNotice(1L);
    verify(messageService, never()).sendViaEcho(1L);
    verify(messageService).sendViaEcho(2L);
    verify(messageService, never()).holdBlockedByNotice(2L);
  }

  @Test
  @DisplayName("should hold a notice whose header was removed")
  void testNoticeWithoutHeaderIsHeld() {
    String text =
        "Hello\n\n"
            + "— (echo-server not reached; this is a local stub. Configure credentials or retry.)";
    when(dao.findReadyDueForSending(any())).thenReturn(List.of(due(1L, text)));

    scheduler.runHourly();

    verify(messageService).holdBlockedByNotice(1L);
    verify(messageService, never()).sendViaEcho(1L);
  }

  @Test
  @DisplayName("should go on with the next message when holding one fails")
  void testHoldFailureDoesNotStopTheRun() {
    when(dao.findReadyDueForSending(any()))
        .thenReturn(List.of(due(1L, "[stub 폴백 — echo 미연결] 시스템을 통해"), due(2L, "가공된 글")));
    doThrow(new IllegalStateException("db")).when(messageService).holdBlockedByNotice(1L);

    scheduler.runHourly();

    verify(messageService).sendViaEcho(2L);
  }

  private EchoNoteMessageDto due(Long id, String text) {
    return EchoNoteMessageDto.builder()
        .id(id)
        .recipientEmail("someone@example.com")
        .originalMessage("잘 지내고 있니")
        .aiGeneratedMessage(text)
        .locale("ko")
        .status("READY")
        .scheduledAt(LocalDateTime.now().minusMinutes(5))
        .build();
  }
}
