package com.ifonly.museagent.service;

import com.ifonly.museagent.client.EchoServerClient;
import com.ifonly.museagent.exception.EchoServerConnectionException;
import com.ifonly.museagent.util.EchoNotePreviewNotice;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Echo Note AI 프리뷰 생성기 — echo-server 의 {@code POST /api/external/echo-note/preview} 호출.
 *
 * <p>echo 호출 실패 (네트워크 단절, 자격증명 미설정, echo 다운, AI LLM 장애 등) 는 예외 대신 {@link PreviewResult#failure} 로
 * 돌려준다. 실패를 대신하는 글은 만들지 않는다 — 가공본 자리에 저장되면 그대로 받는 분에게 발송될 수 있기 때문. 보관 · 직접 편집 · 마침은 echo 없이도 동작한다.
 *
 * @author if-only
 * @version 0.3.0
 */
@Component
@Slf4j
public class EchoNotePreviewGenerator {

  private final EchoServerClient echoServerClient;

  @Autowired
  public EchoNotePreviewGenerator(EchoServerClient echoServerClient) {
    this.echoServerClient = echoServerClient;
  }

  /** Preview 결과. 실패하면 {@code text} 는 null 이고 {@code failureReason} 에 짧은 사유 라벨이 담긴다. */
  public record PreviewResult(String text, boolean failed, String failureReason) {
    public static PreviewResult success(String text) {
      return new PreviewResult(text, false, null);
    }

    public static PreviewResult failure(String reason) {
      return new PreviewResult(null, true, reason);
    }
  }

  /**
   * 원본 메시지의 echo-server LLM 가공본을 받아온다.
   *
   * @param originalMessage 사용자 원본 메시지
   * @param locale ko/en/ja
   * @return 가공본, 또는 실패 여부와 사유
   */
  public PreviewResult generate(String originalMessage, String locale) {
    if (originalMessage == null || originalMessage.isBlank()) {
      return PreviewResult.success("");
    }
    try {
      Map<String, Object> response =
          echoServerClient.generateEchoNotePreview(null, originalMessage, locale);
      Object aiGenerated = response == null ? null : response.get("aiGeneratedMessage");
      if (aiGenerated instanceof String s && EchoNotePreviewNotice.matches(s)) {
        // 예전 서버는 가공하지 못하면 고정 문장을 정상 응답으로 돌려준다.
        log.warn("Echo echo-note preview returned a fixed sentence instead of a refined text");
        return PreviewResult.failure("echo 가공 실패");
      }
      if (aiGenerated instanceof String s && !s.isBlank()) {
        return PreviewResult.success(s);
      }
      log.warn("Echo echo-note preview returned empty body");
      return PreviewResult.failure("echo 응답 비어있음");
    } catch (EchoServerConnectionException e) {
      log.warn("Echo echo-note preview failed: {}", e.getMessage());
      return PreviewResult.failure("echo 미연결");
    } catch (Exception e) {
      log.warn("Echo echo-note preview unexpected error", e);
      return PreviewResult.failure("예기치 않은 오류");
    }
  }
}
