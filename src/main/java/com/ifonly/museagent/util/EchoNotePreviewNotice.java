package com.ifonly.museagent.util;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 가공본 자리에 들어온 프리뷰 실패 안내문을 알아보는 유틸 — 판정은 이곳 한 군데에서만 한다.
 *
 * <p>v2.2.1 까지는 프리뷰가 실패하면 안내문이 가공본으로 저장됐다. 지금은 만들지 않지만 이미 저장된 글이 받는 분에게 발송되지 않도록 막는 데 쓴다.
 *
 * <p>사용자가 쓴 글을 잘못 막지 않도록 다음 중 하나일 때만 안내문으로 본다.
 *
 * <ul>
 *   <li>당시 안내문의 머리표 (언어 3종 × 사유 3종) 가 글의 맨 앞에 그대로 있을 때
 *   <li>당시 안내문의 꼬리말 전문이 글 어디에든 있을 때 — 머리표만 지우거나 앞에 글을 덧붙인 경우
 *   <li>앞뒤 공백을 뺀 글 전체가 예전 서버가 돌려주던 고정 문장과 똑같을 때
 * </ul>
 *
 * @author if-only
 * @version 0.2.0
 */
public final class EchoNotePreviewNotice {

  private static final Pattern HEADER =
      Pattern.compile(
          "^\\s*\\[stub (?:폴백|fallback|フォールバック) — (?:echo 응답 비어있음|echo 미연결|예기치 않은 오류)\\]");

  private static final List<String> CLOSING_LINES =
      List.of(
          "(echo-server 와 연결되지 않아 로컬 stub 으로 표시됐어요. 자격증명 설정 또는 재시도를 확인해주세요.)",
          "(echo-server not reached; this is a local stub. Configure credentials or retry.)",
          "(echo-server に接続できないため、これはローカルのスタブ表示です。資格情報の設定や再試行をお願いします。)");

  /** 예전 서버가 가공하지 못했을 때 정상 응답으로 돌려주던 고정 문장. */
  private static final List<String> SERVER_SENTENCES =
      List.of(
          "당신을 기억하는 어느분께서 당신께 마음을 전합니다. 메세지 원문을 그대로 전하지 못하는 점 양해해주시고, "
              + "원문이 궁금하시다면 에코 서비스를 방문해주세요.",
          "Someone who remembers you wishes to pass on a thought. "
              + "We cannot share the full text with you, "
              + "but if you are curious about the original, "
              + "you are welcome to visit the Echo service.",
          "あなたを覚えているどなたかが、お言葉を託されました。原文そのままをお伝えすることはできませんが、"
              + "原文をお知りになりたいときは、どうぞEchoサービスをお訪ねください。");

  private EchoNotePreviewNotice() {}

  /** 가공본이 실패 안내문이면 true. */
  public static boolean matches(String text) {
    return text != null
        && (HEADER.matcher(text).find()
            || CLOSING_LINES.stream().anyMatch(text::contains)
            || SERVER_SENTENCES.contains(text.strip()));
  }
}
