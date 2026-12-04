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

import java.util.List;

/**
 * 텍스트 → 벡터 변환. 현재 구현은 {@link VoyageEmbeddingClient}. 로컬(Ollama 등)로 바꿀 때는 이 인터페이스만 새로 구현하면 된다.
 */
public interface EmbeddingClient {

  /** 검색 품질을 위해 질문과 문서를 구분해서 임베딩한다. */
  enum InputType {
    QUERY, DOCUMENT
  }

  /** 사용할 수 있는 상태인지(API 키 설정 여부 등). */
  boolean isAvailable();

  /** 모델 이름 (DB에 함께 저장해 모델 변경 시 재색인 판단에 사용). */
  String modelName();

  /** 입력 순서대로 벡터를 돌려준다. */
  List<float[]> embed(List<String> texts, InputType inputType);

}
