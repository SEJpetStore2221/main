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

/**
 * 챗봇 답변 아래의 버튼. 누르면 message 를 사용자가 입력한 것처럼 챗봇에 보낸다.
 */
public class ChatAction {

  private final String label;
  private final String message;

  public ChatAction(String label, String message) {
    this.label = label;
    this.message = message;
  }

  /** 질문 문장을 그대로 버튼 글자로 쓰는 버튼 (예: "푸들 키우는 법과 특징 알려줘"). */
  public static ChatAction question(String question) {
    return new ChatAction(question, question);
  }

  public String getLabel() {
    return label;
  }

  public String getMessage() {
    return message;
  }

}
