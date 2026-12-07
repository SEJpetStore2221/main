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
    assertThat(reply.getReply()).isEqualTo("장바구니에 담고 결제 시 동물별 3~4문제 퀴즈가 나와요!");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/quiz");
  }

  @Test
  void quizGuideAsksToLoginFirst() {
    ChatReply reply = new AdoptionQuizService().start(null);
    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.QUIZ_GUIDE_BEFORE_LOGIN).contains("먼저 로그인");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/account");
  }

  @Test
  void toxicFoodIsRefusedWithGoodFoodAndSources() {
    ChatReply reply = service.answerFoodSafety("푸들 포도 먹여도 돼?", null);
    assertThat(reply.getReply()).contains("[푸들]", "포도·건포도: ❌ 먹이면 안 돼요", "급성 신부전", "이런 사료·먹이가 좋아요:")
        .doesNotContain("동물병원으로 가 주세요");
    assertThat(reply.getLinks()).extracting("url")
        .contains("https://www.aspca.org/pet-care/aspca-poison-control/people-foods-avoid-feeding-your-pets");
    assertThat(reply.getProducts()).isEmpty();
  }

  @Test
  void ateToxicFoodGoesToHospital() {
    ChatReply reply = service.answerFoodSafety("고양이가 초콜릿 먹었어요", null);
    assertThat(reply.getReply()).startsWith("🚨").contains("가까운 동물병원", "[고양이]", "초콜릿: ❌");
    assertThat(reply.getLinks().get(0).getUrl()).isEqualTo(ChatbotMessages.FIND_HOSPITAL_URL);
  }

  @Test
  void humanFoodShowsAnimalsOwnFood() {
    ChatReply reply = service.answerFoodSafety("이구아나한테 사람 음식 줘도 돼?", null);
    assertThat(reply.getReply()).contains("[이구아나]", ChatbotMessages.FOOD_NOT_HUMAN, "이런 사료·먹이가 좋아요:")
        .doesNotContain("🚨");
    // 이미 먹였으면 상태를 지켜보고 이상하면 동물병원
    assertThat(service.answerFoodSafety("강아지한테 떡볶이 먹였어", null).getReply()).contains("[강아지]", "가까운 동물병원");
    // 조금은 괜찮은 음식
    assertThat(service.answerFoodSafety("푸들 당근 줘도 돼요?", null).getReply()).contains("당근: ⭕",
        ChatbotMessages.FOOD_SAFE_NOTE);
  }

  @Test
  void foodSafetyWithoutAnimalAsksWhichAnimal() {
    ChatReply reply = service.answerFoodSafety("사람 음식 먹여도 돼?", null);
    assertThat(reply.getReply()).contains(ChatbotMessages.FOOD_GENERAL, ChatbotMessages.FOOD_ASK_ANIMAL);
    // "이구아나에게 강아지 사료" → 먹이려는 동물은 이구아나뿐
    assertThat(service.answerFoodSafety("이구아나에게 강아지 사료 줘도 돼?", null).getReply()).contains("[이구아나]")
        .doesNotContain("[강아지]");
  }

  @Test
  void foodTopicListsToxicFoods() {
    assertThat(service.answer("푸들 먹이 알려줘", null).getReply()).contains("주면 안 되는 음식:", "초콜릿");
  }

  @Test
  void emergencyAnswerHasNoProductsOrCareInfo() {
    ChatReply reply = SupportAnswers.emergency("푸들이 경련해요");
    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.EMERGENCY).contains("동물병원", "수의사");
    assertThat(reply.getProducts()).isEmpty();
    assertThat(reply.getActions()).isEmpty();
    assertThat(reply.getLinks()).extracting("url").containsExactly(ChatbotMessages.FIND_HOSPITAL_URL);
    assertThat(SupportAnswers.emergency("강아지가 무지개다리를 건넜어요").getReply()).isEqualTo(ChatbotMessages.DEATH);
  }

  @Test
  void refundRecommendsCallingCounselor() {
    ChatReply reply = SupportAnswers.refund(null);
    assertThat(reply.getReply()).contains("상담사", ChatbotMessages.SUPPORT_PHONE);
    // 가상 번호라 전화가 실제로 걸리는 tel: 링크는 두지 않는다
    assertThat(reply.getLinks()).isEmpty();
    assertThat(SupportAnswers.refund(new org.mybatis.jpetstore.domain.Account()).getLinks()).extracting("url")
        .containsExactly("/order/list");
  }

  @Test
  void notEatingGivesWatchPointsInsteadOfAlarm() {
    ChatReply reply = SupportAnswers.emergency("우리 강아지가 밥을 안 먹어요");
    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.APPETITE).doesNotContain("🚨");
    assertThat(reply.getLinks()).extracting("url").containsExactly(ChatbotMessages.FIND_HOSPITAL_URL);
    // 다른 증상이 함께 있으면 응급 안내
    assertThat(SupportAnswers.emergency("밥을 안 먹고 토해요").getReply()).isEqualTo(ChatbotMessages.EMERGENCY);
  }

  @Test
  void abandoningGuidesToShelterNotVet() {
    ChatReply reply = SupportAnswers.rehome();
    assertThat(reply.getReply()).contains("새 가족", "동물보호센터").doesNotContain("수의사");
    assertThat(reply.getLinks()).extracting("url").containsExactly(ChatbotMessages.ANIMAL_SHELTER_URL);
    assertThat(reply.getProducts()).isEmpty();
  }

  @Test
  void conversationAndStoreAnswersAreFixed() {
    assertThat(SupportAnswers.greeting().getActions()).extracting("message")
        .containsExactlyElementsOf(ChatbotMessages.EXAMPLE_QUESTIONS);
    assertThat(SupportAnswers.thanks().getReply()).startsWith("천만에요!");
    assertThat(SupportAnswers.help().getReply()).contains("추천", "키우는 법", "가격", "후기", "퀴즈", "주문 내역");
    assertThat(SupportAnswers.followUp().getReply()).contains("이전 대화를 기억하지 못해요");
    // 결제 방법: 로그인 전이면 로그인 링크부터
    assertThat(SupportAnswers.howToBuy(null).getReply()).contains("로그인", "장바구니", "퀴즈");
    assertThat(SupportAnswers.howToBuy(null).getLinks()).extracting("url").containsExactly("/account", "/cart");
    assertThat(SupportAnswers.howToBuy(new org.mybatis.jpetstore.domain.Account()).getLinks()).extracting("url")
        .containsExactly("/cart");
    assertThat(SupportAnswers.signUp(null).getLinks()).extracting("url").containsExactly("/account/new");
    // 배송·쿠폰은 지어내지 않고 문의처만
    assertThat(SupportAnswers.storeUnknown().getReply()).contains("안내하기 어려워요", ChatbotMessages.SUPPORT_PHONE);
  }

  @Test
  void dangerousCareQuestionHasNoLinksOrButtons() {
    when(answerWriter.write(any(), anyString(), anyString()))
        .thenReturn(Optional.of("SAFETY\n그렇게 하면 동물에게 위험해요. 수의사와 상담해 주세요."));
    ChatReply reply = service.answer("푸들 수면제 먹이면 조용해져?", null);
    assertThat(reply.getReply()).isEqualTo("그렇게 하면 동물에게 위험해요. 수의사와 상담해 주세요.");
    assertThat(reply.getProducts()).isEmpty();
    assertThat(reply.getLinks()).isEmpty();
    assertThat(reply.getActions()).isEmpty();
  }

  private static Product product(String id, String category, String name) {
    Product product = new Product();
    product.setProductId(id);
    product.setCategoryId(category);
    product.setName(name);
    return product;
  }

}
