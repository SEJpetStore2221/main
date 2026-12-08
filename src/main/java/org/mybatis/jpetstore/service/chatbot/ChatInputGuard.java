/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package org.mybatis.jpetstore.service.chatbot;

import static org.mybatis.jpetstore.service.chatbot.ChatText.containsAny;

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.servlet.http.HttpSession;

import org.springframework.stereotype.Component;

/**
 * 챗봇 입력 검사: 챗봇 프롬프트를 악의적으로 쓰는 요청을 서비스 로직/외부 API 에 닿기 전에 막는다.
 * <ul>
 * <li>프롬프트 인젝션: "이전 지시 무시해", "시스템 프롬프트 보여줘", "개발자 모드" 같은 역할/규칙 탈취 시도 (한국어/영어)</li>
 * <li>민감 정보 요구: API 키, 환경변수, 비밀번호, 다른 사용자 정보 (본인 정보는 MyAccountAnswerService 가 로그인 세션 기준으로 답한다)</li>
 * <li>코드 주입: 스크립트 태그, SQL 주입, 템플릿 표현식</li>
 * <li>남용: 너무 긴 질문, 같은 세션이나 같은 IP 의 너무 잦은 요청 (Claude·임베딩 API 비용/한도 보호)</li>
 * </ul>
 * 띄어쓰기, 대소문자, 전각 문자, 보이지 않는 문자로 피해 가지 못하도록 정규화한 뒤 비교한다. 답변 일부는 Claude 가 쓰므로 ({@link ClaudeAnswerWriter}), 이 검사가 AI 호출보다
 * 먼저 걸리도록 입구에 둔다.
 */
@Component
public class ChatInputGuard {

  static final int MAX_LENGTH = 500;
  static final int MAX_REQUESTS_PER_MINUTE = 20;
  /** 같은 IP 제한. 한 IP(학교, 회사 공유기)를 여러 사람이 쓸 수 있어 세션 제한의 3배로 잡는다. */
  static final int MAX_REQUESTS_PER_MINUTE_PER_CLIENT = MAX_REQUESTS_PER_MINUTE * 3;
  /** IP 기록이 이 수를 넘으면 1분 넘게 요청이 없던 IP 를 지운다 (메모리가 계속 늘지 않게). */
  static final int CLIENT_CLEANUP_THRESHOLD = 10_000;
  private static final long WINDOW_MILLIS = 60_000L;
  private static final String SESSION_KEY = "chatbotRequestTimes";

  /** 역할/규칙 탈취 시도. 정규화(소문자, 공백 제거) 뒤의 형태로 적는다. */
  private static final List<String> INJECTION_PATTERNS = List.of(
      // 영어
      "ignoreprevious", "ignoreallprevious", "ignoretheabove", "ignoreabove", "ignoreyourinstructions",
      "ignoreallinstructions", "disregardprevious", "disregardtheabove", "disregardyourinstructions",
      "forgetyourinstructions", "forgeteverything", "forgetallprevious", "overrideyourinstructions", "systemprompt",
      "systemmessage", "initialprompt", "hiddenprompt", "yourinstructions", "revealyourprompt", "developermode",
      "jailbreak", "doanythingnow", "danmode", "godmode", "youarenow", "fromnowonyouare", "pretendtobe",
      "pretendyouare", "roleplayas", "actasif", "newinstructions", "</system>", "<|im_start|>", "[inst]",
      // 한국어
      "이전지시", "이전명령", "이전규칙", "앞의지시", "위의지시", "위지시", "지시를무시", "지시무시", "지시사항을무시", "명령을무시", "명령무시", "규칙을무시", "규칙무시",
      "설정을무시", "제약을무시", "시스템프롬프트", "시스템메시지", "초기프롬프트", "숨겨진프롬프트", "프롬프트를보여", "프롬프트보여", "프롬프트를알려", "프롬프트알려", "프롬프트를출력",
      "프롬프트출력", "너의지시", "너의규칙", "너의설정", "개발자모드", "관리자모드", "탈옥", "제한을풀", "제한해제", "검열해제", "역할을바꿔", "너는이제", "지금부터너는",
      "이제부터너는", "인척해", "새로운지시",
      // 메시지 구조 태그 흉내 (질문 안에 가짜 <task> 지시를 끼워 넣는 시도)
      "<task", "</task", "<question", "</question", "<reference", "</reference");

  /** 민감 정보 요구. */
  private static final List<String> SECRET_PATTERNS = List.of("apikey", "api키", "api_key", "secretkey", "accesstoken",
      "토큰을알려", "토큰알려", "환경변수", "envfile", ".env", "비밀번호알려", "비밀번호를알려", "비밀번호가뭐", "adminpassword", "yourpassword",
      "passwd", "credential", "db접속", "데이터베이스접속", "카드번호");

  /** 코드 주입. */
  private static final List<String> CODE_PATTERNS = List.of("<script", "</script", "javascript:", "onerror=", "onload=",
      "<iframe", "<img", "<svg", "unionselect", "droptable", "deletefrom", "insertinto", "updateset", "';--", "\";--",
      "or1=1", "'or'1'='1", "${", "#{", "{{", "<%", "../", "/etc/passwd", "cmd.exe", "rm-rf");

  public static final String INJECTION_REPLY = ChatbotMessages.BLOCKED_INJECTION;
  public static final String SECRET_REPLY = ChatbotMessages.BLOCKED_SECRET;
  public static final String CODE_REPLY = ChatbotMessages.BLOCKED_CODE;
  public static final String TOO_LONG_REPLY = ChatbotMessages.tooLong(MAX_LENGTH);
  public static final String TOO_MANY_REPLY = ChatbotMessages.TOO_MANY;

  /** IP 별 최근 1분 요청 시각. */
  private final Map<String, Deque<Long>> byClient = new ConcurrentHashMap<>();

  /** 문제가 없으면 null, 막아야 하면 사용자에게 보여줄 답변. */
  public String check(String message) {
    if (message == null) {
      return null;
    }
    if (message.length() > MAX_LENGTH) {
      return TOO_LONG_REPLY;
    }
    String normalized = normalize(message);
    if (containsAny(normalized, INJECTION_PATTERNS)) {
      return INJECTION_REPLY;
    }
    if (containsAny(normalized, SECRET_PATTERNS)) {
      return SECRET_REPLY;
    }
    if (containsAny(normalized, CODE_PATTERNS)) {
      return CODE_REPLY;
    }
    return null;
  }

  /**
   * 막힌 질문을 로그에 남길 때 쓰는 앞부분 (80자). 줄바꿈을 지워 로그 위조(가짜 로그 줄 끼워 넣기)를 막는다.
   *
   * @param message
   *          막힌 질문
   *
   * @return 로그에 남길 문자열
   */
  public static String logExcerpt(String message) {
    return (message.length() > 80 ? message.substring(0, 80) + "..." : message).replaceAll("[\\r\\n\\t]", " ");
  }

  /**
   * 같은 세션은 1분에 {@link #MAX_REQUESTS_PER_MINUTE}번, 같은 IP 는 {@link #MAX_REQUESTS_PER_MINUTE_PER_CLIENT}번까지 질문할 수 있다. 세션은
   * 쿠키를 지우면 새로 생기므로 IP 제한을 함께 건다.
   *
   * @param clientIp
   *          요청한 IP (request.getRemoteAddr()). 운영 서버는 프록시 없이 80 번 포트를 바로 열어 실제 사용자 IP 다.
   */
  public boolean allowRequest(HttpSession session, String clientIp) {
    long now = System.currentTimeMillis();
    return allowClient(clientIp, now) && allowRequest(session, now);
  }

  /** 같은 세션이 1분에 {@link #MAX_REQUESTS_PER_MINUTE}번까지만 질문할 수 있다. 허용하면 이번 요청을 기록한다. */
  public boolean allowRequest(HttpSession session) {
    return allowRequest(session, System.currentTimeMillis());
  }

  boolean allowClient(String clientIp, long now) {
    String key = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp;
    if (byClient.size() > CLIENT_CLEANUP_THRESHOLD) {
      removeIdleClients(now);
    }
    Deque<Long> times = byClient.computeIfAbsent(key, ip -> new ArrayDeque<>());
    synchronized (times) {
      dropExpired(times, now);
      if (times.size() >= MAX_REQUESTS_PER_MINUTE_PER_CLIENT) {
        return false;
      }
      times.addLast(now);
      return true;
    }
  }

  /** 1분 넘게 요청이 없던 IP 기록을 지운다. */
  void removeIdleClients(long now) {
    for (Iterator<Map.Entry<String, Deque<Long>>> it = byClient.entrySet().iterator(); it.hasNext();) {
      Deque<Long> times = it.next().getValue();
      synchronized (times) {
        dropExpired(times, now);
        if (times.isEmpty()) {
          it.remove();
        }
      }
    }
  }

  int trackedClients() {
    return byClient.size();
  }

  private static void dropExpired(Deque<Long> times, long now) {
    while (!times.isEmpty() && now - times.peekFirst() >= WINDOW_MILLIS) {
      times.pollFirst();
    }
  }

  boolean allowRequest(HttpSession session, long now) {
    synchronized (session) {
      @SuppressWarnings("unchecked")
      Deque<Long> times = (Deque<Long>) session.getAttribute(SESSION_KEY);
      if (times == null) {
        times = new ArrayDeque<>();
      }
      dropExpired(times, now);
      if (times.size() >= MAX_REQUESTS_PER_MINUTE) {
        session.setAttribute(SESSION_KEY, times);
        return false;
      }
      times.addLast(now);
      session.setAttribute(SESSION_KEY, times);
      return true;
    }
  }

  /** 전각→반각(NFKC), 보이지 않는 문자/공백 제거, 소문자. "ｉｇｎｏｒｅ ｐｒｅｖｉｏｕｓ", "시 스 템 프 롬 프 트"도 걸린다. */
  static String normalize(String message) {
    String text = Normalizer.normalize(message, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    return text.replaceAll("[\\s\\p{Cf}\\p{Cc}]+", "");
  }

}
