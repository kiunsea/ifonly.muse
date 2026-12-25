package com.ifonly.museagent.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ifonly.museagent.config.EchoUrlWhitelist;
import com.ifonly.museagent.dto.EchoNoteMessageDto;
import com.ifonly.museagent.service.ChangelogVersionService;
import com.ifonly.museagent.service.EchoContinuationExchangeService;
import com.ifonly.museagent.service.EchoCredentialUpdater;
import com.ifonly.museagent.service.EchoNoteMessageService;
import com.ifonly.museagent.service.SecureConfigService;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.View;
import org.springframework.web.util.HtmlUtils;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Echo Note 보관함 페이지 렌더 테스트.
 *
 * <p>실제 템플릿과 메시지 파일을 Thymeleaf 로 렌더한다. 앱 전체 · DB · 포트는 쓰지 않는다.
 *
 * @author if-only
 * @version 0.1.0
 */
@DisplayName("Echo Note Page Render Tests")
class EchoNotePageRenderTest {

  private static final String BADGE_READY = "page.echo_note.preview.ready";
  private static final String BADGE_ABSENT = "page.echo_note.preview.absent";
  private static final String BADGE_NOTICE = "page.echo_note.preview.notice";
  private static final String HINT_NOTICE = "page.echo_note.preview.notice.hint";
  private static final String HINT_HELD = "page.echo_note.preview.notice.held";
  private static final String HINT_READY_AGAIN = "page.echo_note.preview.held.ready_again";
  private static final List<String> HINTS = List.of(HINT_NOTICE, HINT_HELD, HINT_READY_AGAIN);

  private static final String GOOD_TEXT = "가공된 글";
  private static final String NOTICE_TEXT = "[stub 폴백 — echo 미연결] 시스템을 통해 조용한 마음이 도착했어요.";
  private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 9, 1, 10, 30);

  private GenericWebApplicationContext context;
  private ThymeleafViewResolver viewResolver;

  @BeforeEach
  void setUp() {
    // application.yml 의 spring.messages 설정과 같은 값
    ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
    messageSource.setBasename("messages");
    messageSource.setDefaultEncoding("UTF-8");
    messageSource.setFallbackToSystemLocale(false);

    ClassLoaderTemplateResolver templateResolver = new ClassLoaderTemplateResolver();
    templateResolver.setPrefix("templates/");
    templateResolver.setSuffix(".html");
    templateResolver.setTemplateMode(TemplateMode.HTML);
    templateResolver.setCharacterEncoding("UTF-8");

    SpringTemplateEngine templateEngine = new SpringTemplateEngine();
    templateEngine.setTemplateResolver(templateResolver);
    templateEngine.setTemplateEngineMessageSource(messageSource);

    context = new GenericWebApplicationContext(new MockServletContext());
    context.refresh();

    viewResolver = new ThymeleafViewResolver();
    viewResolver.setApplicationContext(context);
    viewResolver.setTemplateEngine(templateEngine);
    viewResolver.setCharacterEncoding("UTF-8");
  }

  @AfterEach
  void tearDown() {
    context.close();
  }

  @ParameterizedTest
  @ValueSource(strings = {"ko", "en", "ja"})
  @DisplayName("should show the right badge and hint for every kind of message")
  void testRowsInEveryLanguage(String language) throws Exception {
    Properties texts = loadTexts(language);

    String page =
        render(
            Locale.forLanguageTag(language),
            List.of(
                message(1L, "draft@example.com", "DRAFT", GOOD_TEXT, null),
                message(2L, "no-preview@example.com", "DRAFT", null, null),
                message(3L, "notice@example.com", "DRAFT", NOTICE_TEXT, null),
                message(4L, "held@example.com", "DRAFT", NOTICE_TEXT, SCHEDULED_AT),
                message(5L, "repaired@example.com", "DRAFT", GOOD_TEXT, SCHEDULED_AT),
                message(6L, "ready@example.com", "READY", GOOD_TEXT, SCHEDULED_AT)));

    assertThat(page).doesNotContainPattern("\\?\\?[\\w.]+\\?\\?");
    assertThat(page).contains("<html").contains("</html>");
    assertThat(HtmlUtils.htmlUnescape(page))
        .contains(">" + text(texts, "page.echo_note.help.preview_edit_notice") + "</p>");
    assertRow(page, texts, "draft@example.com", "en-badge-has-preview", BADGE_READY, null);
    assertRow(page, texts, "no-preview@example.com", "en-badge-no-preview", BADGE_ABSENT, null);
    assertRow(page, texts, "notice@example.com", "en-badge-no-preview", BADGE_NOTICE, HINT_NOTICE);
    assertRow(page, texts, "held@example.com", "en-badge-no-preview", BADGE_NOTICE, HINT_HELD);
    assertRow(
        page, texts, "repaired@example.com", "en-badge-has-preview", BADGE_READY, HINT_READY_AGAIN);
    assertRow(page, texts, "ready@example.com", "en-badge-has-preview", BADGE_READY, null);
  }

  // ---------------------------------------------------------------------------
  // 헬퍼
  // ---------------------------------------------------------------------------

  private void assertRow(
      String page,
      Properties texts,
      String recipient,
      String badgeClass,
      String badgeKey,
      String hintKey) {
    String row = rowOf(page, recipient);
    assertThat(row)
        .as("badge of %s", recipient)
        .containsPattern(
            "<span class=\"en-badge "
                + badgeClass
                + "\"[^>]*>"
                + Pattern.quote(text(texts, badgeKey))
                + "</span>");
    for (String key : HINTS) {
      String hint = ">" + text(texts, key) + "</small>";
      if (key.equals(hintKey)) {
        assertThat(row).as("hint of %s", recipient).contains(hint);
      } else {
        assertThat(row).as("hint of %s", recipient).doesNotContain(hint);
      }
    }
  }

  /** 받는 분 주소로 표의 한 행을 찾아 HTML 이스케이프를 푼 내용을 돌려준다. */
  private String rowOf(String page, String recipient) {
    int start = page.indexOf("data-recipient=\"" + recipient + "\"");
    assertThat(start).as("row of %s", recipient).isNotNegative();
    return HtmlUtils.htmlUnescape(page.substring(start, page.indexOf("</tr>", start)));
  }

  /** 그 언어의 메시지 파일에 있는 문구. 기본 파일로 대신하지 않으므로 번역 누락도 드러난다. */
  private String text(Properties texts, String key) {
    assertThat(texts.getProperty(key)).as(key).isNotBlank();
    return texts.getProperty(key);
  }

  private Properties loadTexts(String language) throws IOException {
    Properties texts = new Properties();
    try (InputStream in =
            getClass()
                .getClassLoader()
                .getResourceAsStream("messages_" + language + ".properties");
        Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
      texts.load(reader);
    }
    return texts;
  }

  /** 컨트롤러가 채운 모델로 페이지를 렌더한다. */
  private String render(Locale locale, List<EchoNoteMessageDto> messages) throws Exception {
    EchoNoteMessageService service = mock(EchoNoteMessageService.class);
    when(service.getAll()).thenReturn(messages);
    ChangelogVersionService versionService = mock(ChangelogVersionService.class);
    when(versionService.getLatestVersion()).thenReturn("0.0.0");
    EchoNoteMessageController controller =
        new EchoNoteMessageController(
            service,
            versionService,
            mock(EchoContinuationExchangeService.class),
            mock(SecureConfigService.class),
            mock(EchoCredentialUpdater.class),
            mock(EchoUrlWhitelist.class));

    ExtendedModelMap model = new ExtendedModelMap();
    View view =
        viewResolver.resolveViewName(controller.echoNotePage(null, null, null, model), locale);

    MockHttpServletRequest request = new MockHttpServletRequest(context.getServletContext());
    request.addPreferredLocale(locale);
    request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
    MockHttpServletResponse response = new MockHttpServletResponse();
    view.render(model, request, response);
    return response.getContentAsString(StandardCharsets.UTF_8);
  }

  private EchoNoteMessageDto message(
      Long id, String recipient, String status, String text, LocalDateTime scheduledAt) {
    return EchoNoteMessageDto.builder()
        .id(id)
        .recipientEmail(recipient)
        .originalMessage("잘 지내고 있니")
        .aiGeneratedMessage(text)
        .locale("ko")
        .status(status)
        .scheduledAt(scheduledAt)
        .createdAt(LocalDateTime.of(2026, 5, 1, 9, 0))
        .updatedAt(LocalDateTime.of(2026, 5, 1, 9, 0))
        .build();
  }
}
