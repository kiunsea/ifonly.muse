package com.ifonly.museagent.util;

import java.util.regex.Pattern;

/**
 * 가공본 자리에 저장된 프리뷰 실패 안내문을 알아보는 유틸 — 판정은 이곳 한 군데에서만 한다.
 *
 * <p>v2.2.1 까지는 프리뷰가 실패하면 안내문이 가공본으로 저장됐다. 지금은 만들지 않지만 이미 저장된 글이 받는 분에게 발송되지 않도록 막는 데 쓴다.
 *
 * <p>사용자가 쓴 글을 잘못 막지 않도록, 당시 안내문의 머리표 (언어 3종 × 사유 3종) 가 글의 맨 앞에 그대로 있을 때만 안내문으로 본다.
 *
 * @author if-only
 * @version 0.1.0
 */
public final class EchoNotePreviewNotice {

  private static final Pattern HEADER =
      Pattern.compile(
          "^\\s*\\[stub (?:폴백|fallback|フォールバック) — (?:echo 응답 비어있음|echo 미연결|예기치 않은 오류)\\]");

  private EchoNotePreviewNotice() {}

  /** 저장된 가공본이 실패 안내문이면 true. */
  public static boolean matches(String text) {
    return text != null && HEADER.matcher(text).find();
  }
}
