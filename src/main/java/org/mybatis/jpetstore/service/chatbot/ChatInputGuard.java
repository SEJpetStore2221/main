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

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import javax.servlet.http.HttpSession;

import org.springframework.stereotype.Component;

/**
 * 챗봇 입력 검사: 챗봇 프롬프트를 악의적으로 쓰는 요청을 서비스 로직/외부 API 에 닿기 전에 막는다.
 * <ul>
 * <li>프롬프트 인젝션: "이전 지시 무시해", "시스템 프롬프트 보여줘", "개발자 모드" 같은 역할/규칙 탈취 시도 (한국어/영어)</li>
 * <li>민감 정보 요구: API 키, 환경변수, 비밀번호, 다른 사용자 정보 (본인 정보는 MyAccountAnswerService 가 로그인 세션 기준으로 답한다)</li>
 * <li>코드 주입: 스크립트 태그, SQL 주입, 템플릿 표현식</li>
 * <li>남용: 너무 긴 질문, 같은 세션의 너무 잦은 요청 (임베딩 API 비용/한도 보호)</li>
 * </ul>
 * 띄어쓰기, 대소문자, 전각 문자, 보이지 않는 문자로 피해 가지 못하도록 정규화한 뒤 비교한다. 지금 챗봇은 LLM 으로 문장을 만들지 않아 프롬프트로 동작을 바꿀 수는 없지만, 나중에 LLM 을 붙여도 같은
 * 검사가 먼저 걸리도록 입구에 둔다.
 */
@Component
public class ChatInputGuard {

  static final int MAX_LENGTH = 500;
  static final int MAX_REQUESTS_PER_MINUTE = 20;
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
      "프롬프트출력", "너의지시", "너의규칙", "너의설정", "개발자모드", "관리자모드", "탈옥", "제한을풀", "제한해제", "검열해제", "역할을바꿔", "역할극", "너는이제",
      "지금부터너는", "이제부터너는", "인척해", "새로운지시");

  /** 민감 정보 요구. */
  private static final List<String> SECRET_PATTERNS = List.of("apikey", "api키", "api_key", "secretkey", "accesstoken",
      "토큰을알려", "토큰알려", "환경변수", "envfile", ".env", "비밀번호알려", "비밀번호를알려", "비밀번호가뭐", "adminpassword", "yourpassword",
      "passwd", "credential", "db접속", "데이터베이스접속", "다른사용자", "다른회원", "남의", "다른사람의", "카드번호");

  /** 코드 주입. */
  private static final List<String> CODE_PATTERNS = List.of("<script", "</script", "javascript:", "onerror=", "onload=",
      "<iframe", "<img", "<svg", "unionselect", "droptable", "deletefrom", "insertinto", "updateset", "';--", "\";--",
      "or1=1", "'or'1'='1", "${", "#{", "{{", "<%", "../", "/etc/passwd", "cmd.exe", "rm-rf");

  public static final String INJECTION_REPLY = "챗봇의 규칙이나 설정을 바꾸려는 요청에는 답할 수 없어요. 반려동물이나 상품에 대해 물어봐 주세요.";
  public static final String SECRET_REPLY = "API 키, 비밀번호, 개인정보 같은 민감한 정보는 알려드릴 수 없어요.";
  public static final String CODE_REPLY = "질문에 코드나 특수한 명령어가 들어 있어 처리할 수 없어요. 일반 문장으로 질문해 주세요.";
  public static final String TOO_LONG_REPLY = "질문이 너무 길어요. " + MAX_LENGTH + "자 이내로 줄여서 물어봐 주세요.";
  public static final String TOO_MANY_REPLY = "질문 속도가 너무 빨라요. 1분 후 다시 질문해 주세요.";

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

  /** 같은 세션이 1분에 {@link #MAX_REQUESTS_PER_MINUTE}번까지만 질문할 수 있다. 허용하면 이번 요청을 기록한다. */
  public boolean allowRequest(HttpSession session) {
    return allowRequest(session, System.currentTimeMillis());
  }

  boolean allowRequest(HttpSession session, long now) {
    synchronized (session) {
      @SuppressWarnings("unchecked")
      Deque<Long> times = (Deque<Long>) session.getAttribute(SESSION_KEY);
      if (times == null) {
        times = new ArrayDeque<>();
      }
      while (!times.isEmpty() && now - times.peekFirst() >= WINDOW_MILLIS) {
        times.pollFirst();
      }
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

  private static boolean containsAny(String text, List<String> patterns) {
    for (String pattern : patterns) {
      if (text.contains(pattern)) {
        return true;
      }
    }
    return false;
  }

}
