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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.mybatis.jpetstore.domain.Account;
import org.springframework.stereotype.Service;

/**
 * 챗봇에서 "퀴즈"를 물으면 안내하는 곳. 실제 퀴즈는 팀원이 만든 /quiz (QuizController) 에 있다: 장바구니에 담은 동물마다 3~4문제씩(기본 3문제 + 후기 기반 문제 최대 1개) 나오고,
 * 통과해야 결제할 수 있다.
 * <p>
 * 결제(주문)는 로그인해야 할 수 있으므로, 로그인 전에는 로그인부터 안내하고 로그인 링크를 준다. 로그인 후에는 퀴즈 안내와 퀴즈 링크를 준다. 퀴즈 정답은 알려주지 않고, 퀴즈에 나오는 내용(키우는 법,
 * 먹이, 건강, 특징)을 물어보도록 안내한다.
 */
@Service
public class AdoptionQuizService {

  /** "퀴즈 정답 알려줘", "답 알려줘야 퀴즈를 풀지"처럼 정답을 달라는 말. */
  private static final List<String> ANSWER_WORDS = List.of("정답", "답알려", "답좀", "답이뭐", "답뭐", "답을알", "답가르", "답을가르", "답지",
      "알려줘야", "힌트", "커닝", "미리알려");

  /**
   * @param account
   *          로그인한 사용자 (로그인하지 않았으면 null)
   */
  public ChatReply start(Account account) {
    return guide(account);
  }

  public ChatReply submit(Map<String, Object> answers, Account account) {
    return guide(account);
  }

  /**
   * 챗봇 질문에 나온 "퀴즈". 정답을 달라고 하면 정답 대신 공부할 질문을 권하고, 동물 이름이 있으면 그 동물의 [키우는 법·특징 보기] 버튼을 붙인다.
   *
   * @param account
   *          로그인한 사용자 (로그인하지 않았으면 null)
   */
  public ChatReply answer(String question, Account account) {
    String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    // 한국어 이름만으로 찾는다 (DB 조회 없음)
    List<ChatAction> actions = new ArrayList<>(
        PetCareGuide.infoActions(KoreanProductNames.findMentionedByKoreanName(normalized)));
    if (containsAny(normalized, ANSWER_WORDS)) {
      if (actions.isEmpty()) {
        for (String example : ChatbotMessages.QUIZ_STUDY_QUESTIONS) {
          actions.add(ChatAction.question(example));
        }
      }
      return ChatReply.ok(ChatbotMessages.QUIZ_NO_ANSWERS).withActions(actions);
    }
    ChatReply guide = guide(account);
    if (actions.isEmpty()) {
      return guide;
    }
    return ChatReply.okWithLinks(guide.getReply() + "\n" + ChatbotMessages.QUIZ_TOPICS, guide.getLinks())
        .withActions(actions);
  }

  private static ChatReply guide(Account account) {
    if (account == null) {
      return ChatReply.okWithLinks(ChatbotMessages.QUIZ_GUIDE_BEFORE_LOGIN, List.of(ChatLink.LOGIN));
    }
    return ChatReply.okWithLinks(ChatbotMessages.QUIZ_GUIDE, List.of(new ChatLink(ChatbotMessages.LINK_QUIZ, "/quiz")));
  }

}
