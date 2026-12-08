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
package org.mybatis.jpetstore.web.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.service.chatbot.ChatInputGuard;
import org.mybatis.jpetstore.service.chatbot.ChatReply;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

class ChatbotControllerInputTest {

  // only the input guard is real: an empty question must be answered before any other service is touched
  private final ChatbotController controller = new ChatbotController(null, null, null, null, null, null,
      new ChatInputGuard(), null, null);

  @Test
  void missingOrBlankQuestionIsBadRequestNotServerError() {
    Map<String, String> noMessage = new HashMap<>();
    noMessage.put("productId", "FI-SW-01");

    for (Map<String, String> body : new Map[] { noMessage, Map.of("message", "   ") }) {
      ResponseEntity<ChatReply> reply = controller.chat(body, new MockHttpSession(), new MockHttpServletRequest());

      assertThat(reply.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(reply.getBody().getReply()).isEqualTo("질문을 입력해 주세요.");
    }
  }
}
