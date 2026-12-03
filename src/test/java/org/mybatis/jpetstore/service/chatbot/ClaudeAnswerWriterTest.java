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

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClaudeAnswerWriterTest {

  @Test
  void withoutKeyFallsBackWithoutCallingApi() {
    ClaudeAnswerWriter writer = new ClaudeAnswerWriter("", ClaudeAnswerWriter.DEFAULT_MODEL);
    assertThat(writer.isAvailable()).isFalse();
    assertThat(writer.write("푸들 어때?", "Poodle")).isEmpty();
  }

  @Test
  void dropsPreambleThatRestatesTheQuestion() {
    assertThat(ClaudeAnswerWriter
        .withoutPreamble("\"동물 퀴즈 결과\"라는 질문에 대해 주문 내역에 있는 퀴즈 기록을 근거로 답하겠습니다.\n\n• 주문번호 1006: 3문제 중 1문제"))
            .isEqualTo("• 주문번호 1006: 3문제 중 1문제");
    assertThat(ClaudeAnswerWriter.withoutPreamble("'산 동물 퀴즈' 결과는 주문 내역을 기준으로 알려드릴게요. 1005는 3문제 모두 정답이에요."))
        .isEqualTo("1005는 3문제 모두 정답이에요.");
    // 평범한 답은 그대로
    assertThat(ClaudeAnswerWriter.withoutPreamble("핀치는 작고 활발해서 좋아요.")).isEqualTo("핀치는 작고 활발해서 좋아요.");
  }

  @Test
  void defaultsToHaiku55() {
    assertThat(ClaudeAnswerWriter.DEFAULT_MODEL).isEqualTo("claude-haiku-5-5");
  }

}
