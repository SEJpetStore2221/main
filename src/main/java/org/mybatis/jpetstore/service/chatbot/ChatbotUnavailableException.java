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
 * 외부 AI 서비스(임베딩 API 등)를 쓸 수 없을 때. 컨트롤러에서 503 으로 변환한다.
 */
public class ChatbotUnavailableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public ChatbotUnavailableException(String message) {
    super(message);
  }

  public ChatbotUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }

}
