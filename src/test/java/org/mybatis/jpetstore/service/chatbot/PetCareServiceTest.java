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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PetCareServiceTest {

  @Mock
  private ProductEmbeddingMapper mapper;

  @Mock
  private ClaudeAnswerWriter answerWriter;

  @InjectMocks
  private PetCareService service;

  @BeforeEach
  void setUp() {
    when(mapper.getAllProducts())
        .thenReturn(List.of(product("K9-PO-02", "DOGS", "Poodle"), product("K9-RT-01", "DOGS", "Golden Retriever"),
            product("K9-RT-02", "DOGS", "Labrador Retriever"), product("RP-LI-02", "REPTILES", "Iguana")));
  }

  @Test
  void answersOnlyAskedTopicWithSources() {
    ChatReply reply = service.answer("푸들 잘 걸리는 병 알려줘", null);
    assertThat(reply.getReply()).contains("[푸들]", "잘 걸리는 병:", "애디슨병", "수의사").doesNotContain("먹이:", "키우는 법:");
    assertThat(reply.getProducts()).extracting("productId").containsExactly("K9-PO-02");
    assertThat(reply.getLinks()).isNotEmpty().allSatisfy(link -> assertThat(link.getUrl()).startsWith("https://"));
  }

  @Test
  void allTopicsWhenNoneAsked() {
    ChatReply reply = service.answer("Iguana 성격이랑 먹이", null);
    assertThat(reply.getReply()).contains("먹이:", "특징:").doesNotContain("키우는 법:");
    assertThat(service.answer("이구아나?", null).getReply()).contains("키우는 법:", "먹이:", "특징:", "잘 걸리는 병:");
  }

  @Test
  void claudeWritesAnswerFromGuideOnly() {
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.CARE), eq("푸들 산책은 하루 몇 번?"), contains("애디슨병")))
        .thenReturn(Optional.of("푸들은 매일 산책과 놀이가 필요해요."));

    ChatReply reply = service.answer("푸들 산책은 하루 몇 번?", null);

    assertThat(reply.getReply()).startsWith("푸들은 매일 산책과 놀이가 필요해요.").endsWith(ChatbotMessages.CARE_DISCLAIMER);
    assertThat(reply.getLinks()).isNotEmpty();
  }

  @Test
  void templateWhenClaudeUnavailable() {
    when(answerWriter.write(any(), anyString(), anyString())).thenReturn(Optional.empty());
    assertThat(service.answer("푸들 성격", null).getReply()).contains("[푸들]", "특징:");
  }

  @Test
  void whyQuestionGivesTraitsAndCareAsReasons() {
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.CARE_REASON), eq("왜 이구아나가 초보자에게 좋아?"),
        argThat(reference -> !reference.contains("키우기 좋은지")))).thenReturn(Optional.of("이구아나는 초식성이라 먹이 준비가 단순해서 좋아요."));
    assertThat(service.answer("왜 이구아나가 초보자에게 좋아?", null).getReply()).startsWith("이구아나는 초식성이라");
    assertThat(PetCareService.topicsOf("왜 이구아나가 좋아?")).containsExactly(PetCareService.Topic.TRAITS,
        PetCareService.Topic.CARE);
  }

  @Test
  void retrieverCoversBoth() {
    ChatReply reply = service.answer("리트리버 운동량", null);
    assertThat(reply.getProducts()).extracting("productId").containsExactly("K9-RT-01", "K9-RT-02");
    assertThat(service.answer("골든 리트리버 운동량", null).getProducts()).extracting("productId").containsExactly("K9-RT-01");
  }

  @Test
  void usesCurrentProductOnlyWhenReferred() {
    assertThat(service.answer("이 아이 먹이는 뭐 줘요?", "RP-LI-02").getReply()).contains("[이구아나]");
    // 동물을 특정하지 못하면 null → 상품 추천으로 넘어간다
    assertThat(service.answer("키우기 쉬운 동물 추천해줘", "RP-LI-02")).isNull();
    assertThat(service.answer("키우기 쉬운 동물 추천해줘", null)).isNull();
  }

  @Test
  void everyProductHasGuideWithSources() {
    for (String id : List.of("AV-CB-01", "AV-SB-02", "FI-FW-01", "FI-FW-02", "FI-SW-01", "FI-SW-02", "FL-DLH-02",
        "FL-DSH-01", "K9-BD-01", "K9-CW-01", "K9-DL-01", "K9-PO-02", "K9-RT-01", "K9-RT-02", "RP-LI-02", "RP-SN-01")) {
      PetCareGuide.Entry entry = PetCareGuide.of(id);
      assertThat(entry).as(id).isNotNull();
      assertThat(entry.sources).as(id).isNotEmpty();
    }
  }

  @Test
  void quizGuideLinksToQuizPageAfterLogin() {
    ChatReply reply = new AdoptionQuizService().start(new org.mybatis.jpetstore.domain.Account());
    assertThat(reply.getStatus()).isEqualTo("ok");
    assertThat(reply.getReply()).isEqualTo("장바구니에 담고 결제 시 동물별 3문제 퀴즈가 나와요!");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/quiz");
  }

  @Test
  void quizGuideAsksToLoginFirst() {
    ChatReply reply = new AdoptionQuizService().start(null);
    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.QUIZ_GUIDE_BEFORE_LOGIN).contains("먼저 로그인");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/account");
  }

  private static Product product(String id, String category, String name) {
    Product product = new Product();
    product.setProductId(id);
    product.setCategoryId(category);
    product.setName(name);
    return product;
  }

}
