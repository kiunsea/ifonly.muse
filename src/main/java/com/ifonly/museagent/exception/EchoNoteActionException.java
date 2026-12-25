package com.ifonly.museagent.exception;

/**
 * Echo Note 작업을 진행할 수 없을 때 던지는 예외.
 *
 * <p>{@link Code} 를 응답에 함께 실어, 화면이 사용자의 언어로 안내할 수 있게 한다. {@code message} 는 코드를 모르는 호출 측을 위한 기본 문구.
 *
 * @author if-only
 * @version 0.1.0
 */
public class EchoNoteActionException extends IllegalStateException {

  /** 화면이 문구를 고르는 데 쓰는 사유 코드. */
  public enum Code {
    /** 프리뷰를 만들지 못함. 저장된 내용은 바뀌지 않음. */
    PREVIEW_FAILED,
    /** 가공본 자리에 프리뷰 실패 안내문이 저장돼 있어 마침·발송할 수 없음. */
    STORED_NOTICE
  }

  private final Code code;

  /**
   * Constructor with code and message
   *
   * @param code reason code
   * @param message default message
   */
  public EchoNoteActionException(Code code, String message) {
    super(message);
    this.code = code;
  }

  public Code getCode() {
    return code;
  }
}
