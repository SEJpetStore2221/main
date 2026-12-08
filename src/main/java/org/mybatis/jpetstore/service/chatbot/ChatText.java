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

import java.util.Arrays;
import java.util.Collection;

/**
 * 챗봇 질문 문장을 키워드로 살펴볼 때 쓰는 공통 도구.
 */
final class ChatText {

  private ChatText() {
  }

  /** text 에 words 중 하나라도 들어 있는지. 대소문자·띄어쓰기 정리는 부르는 쪽에서 미리 한다. */
  static boolean containsAny(String text, Collection<String> words) {
    for (String word : words) {
      if (text.contains(word)) {
        return true;
      }
    }
    return false;
  }

  /** {@link #containsAny(String, Collection)} 의 낱말 나열 형태. */
  static boolean containsAny(String text, String... words) {
    return containsAny(text, Arrays.asList(words));
  }

}
