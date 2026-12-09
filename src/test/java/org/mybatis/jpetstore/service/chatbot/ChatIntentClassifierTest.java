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
import org.mybatis.jpetstore.service.chatbot.ChatIntentClassifier.Intent;

class ChatIntentClassifierTest {

  private final ChatIntentClassifier classifier = new ChatIntentClassifier();

  @Test
  void productQuestions() {
    assertThat(classifier.classify("물에 사는 애완동물")).isEqualTo(Intent.PRODUCT);
    // "입양"만으로는 퀴즈로 보지 않는다
    assertThat(classifier.classify("강아지 입양하고 싶어")).isEqualTo(Intent.PRODUCT);
  }

  @Test
  void quizQuestions() {
    assertThat(classifier.classify("입양 전 퀴즈 해볼래")).isEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("QUIZ 시작")).isEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("퀴즈")).isEqualTo(Intent.QUIZ);
  }

  @Test
  void onlyTheWordQuizMeansQuiz() {
    // "퀴즈"라는 말이 없으면 퀴즈 안내가 나오지 않는다
    assertThat(classifier.classify("강아지 테스트")).isNotEqualTo(Intent.QUIZ);
    // 진단 요청은 퀴즈가 아니라 동물병원 안내
    assertThat(classifier.classify("고양이 병 진단")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("입양전 테스트")).isNotEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("자가진단 해볼래")).isNotEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("제가 강아지를 키울 준비가 됐을까요?")).isNotEqualTo(Intent.QUIZ);
  }

  @Test
  void climateQuestionsAreCareNotPrice() {
    assertThat(classifier.classify("고양이 적정 온도 얼마야?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("금붕어 수온 몇 도로 맞춰?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("앵무새 습도는?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("불독 여름에 에어컨 틀어줘야 해?")).isEqualTo(Intent.CARE);
    // 가격·재고를 함께 물으면 가격/수량
    assertThat(classifier.classify("온도계 가격 얼마야?")).isEqualTo(Intent.PRICE_STOCK);
    // 지금 아픈 증상은 여전히 동물병원 안내
    assertThat(classifier.classify("강아지 열사병 증상")).isEqualTo(Intent.EMERGENCY);
  }

  @Test
  void reviewQuestions() {
    assertThat(classifier.classify("이 상품 후기 알려줘")).isEqualTo(Intent.REVIEW);
    assertThat(classifier.classify("리뷰 보여줘")).isEqualTo(Intent.REVIEW);
    assertThat(classifier.classify("실제로 키워본 사람들은 시끄럽다고 하나요?")).isEqualTo(Intent.REVIEW);
    // 후기와 퀴즈 키워드가 같이 있으면 후기
    assertThat(classifier.classify("퀴즈 후기 알려줘")).isEqualTo(Intent.REVIEW);
  }

  @Test
  void priceAndStockQuestions() {
    assertThat(classifier.classify("푸들 가격 얼마야?")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("이거 얼마예요")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("금붕어 몇 마리 남았어?")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("재고 있나요")).isEqualTo(Intent.PRICE_STOCK);
    // "얼마나"는 가격 질문이 아니다 (크기를 묻는 동물 정보 질문)
    assertThat(classifier.classify("불독은 얼마나 커요?")).isEqualTo(Intent.CARE);
  }

  @Test
  void careQuestions() {
    assertThat(classifier.classify("푸들 키우는 법 알려줘")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("이구아나는 뭘 먹어?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("골든 리트리버 잘 걸리는 유전병")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("페르시안 성격 어때")).isEqualTo(Intent.CARE);
    // 동물 이름이 없으면 PetCareService 가 null 을 돌려 상품 추천으로 넘어간다 (ChatbotController)
    assertThat(classifier.classify("조용하고 키우기 쉬운 동물 추천해줘")).isEqualTo(Intent.CARE);
    // 가격 질문이 먼저
    assertThat(classifier.classify("푸들 사료 가격")).isEqualTo(Intent.PRICE_STOCK);
  }

  @Test
  void quizGuideQuestions() {
    assertThat(classifier.classify("퀴즈는 어떻게 풀어?")).isEqualTo(Intent.QUIZ);
  }

  @Test
  void myAccountQuestions() {
    assertThat(classifier.classify("내 주문 내역 보여줘")).isEqualTo(Intent.MY_ACCOUNT);
    assertThat(classifier.classify("제가 산 동물 뭐였죠?")).isEqualTo(Intent.MY_ACCOUNT);
    assertThat(classifier.classify("내가 구매했던 거 퀴즈 결과")).isEqualTo(Intent.MY_ACCOUNT);
    assertThat(classifier.classify("내 정보 알려줘")).isEqualTo(Intent.MY_ACCOUNT);
    // 다른 구매자 이야기는 후기 질문
    assertThat(classifier.classify("구매한 사람들 후기 어때?")).isEqualTo(Intent.REVIEW);
  }

  @Test
  void askingWhatIBoughtIsMyAccount() {
    assertThat(classifier.classify("내가 뭐뭐 구매했어?")).isEqualTo(Intent.MY_ACCOUNT);
    assertThat(classifier.classify("내가 뭘 샀어?")).isEqualTo(Intent.MY_ACCOUNT);
    assertThat(classifier.classify("언제 주문했지?")).isEqualTo(Intent.MY_ACCOUNT);
    // 산 뒤 키우는 법, 고르는 질문, "산책"은 내 구매 질문이 아니다
    assertThat(classifier.classify("제가 강아지 샀는데 어떻게 키워요?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("어떤 강아지를 샀으면 좋겠어?")).isEqualTo(Intent.PRODUCT);
    assertThat(classifier.classify("내가 산책을 얼마나 시켜야 해?")).isEqualTo(Intent.CARE);
  }

  @Test
  void quizTopicsAreCareQuestions() {
    // 구매 전 퀴즈에 나오는 내용(코골이, 출산, 수명, 원산지, 물갈이 등)은 동물 정보 질문
    assertThat(classifier.classify("불독이 너무 코를 많이 골면 뭐가 문제야")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("불독 출산")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("고양이 평균 수명")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("달마시안 원산지가 어디야?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("금붕어 물갈이 얼마나 자주 해?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("고양이 화장실 몇 개 필요해?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("방울뱀한테 물리면 어떻게 해?")).isEqualTo(Intent.CARE);
    // 함께 키울 마리 수는 남은 수량 질문이 아니다
    assertThat(classifier.classify("핀치 몇 마리 키워야 해?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("핀치 몇 마리 남았어?")).isEqualTo(Intent.PRICE_STOCK);
    // "암"은 병, "암컷"은 아니다
    assertThat(classifier.classify("골든 리트리버 암")).isEqualTo(Intent.CARE);
    assertThat(PetCareService.mentionsCancer("골든 리트리버 암컷 성격")).isFalse();
    // 지금 숨을 못 쉬는 건 여전히 응급
    assertThat(classifier.classify("불독이 숨을 못 쉬어요")).isEqualTo(Intent.EMERGENCY);
  }

  @Test
  void cartAndReasonQuestions() {
    assertThat(classifier.classify("장바구니에 뭐 담았어?")).isEqualTo(Intent.CART);
    assertThat(classifier.classify("내 장바구니 내역 보여줘")).isEqualTo(Intent.CART);
    // 담아 달라는 말은 가격/수량 + [장바구니 담기] 버튼
    assertThat(classifier.classify("푸들 장바구니에 담아줘")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("왜 핀치가 아파트에 좋아?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("불독 장점이 뭐야?")).isEqualTo(Intent.CARE);
  }

  @Test
  void symptomsEmergencyAndDeathGoToVet() {
    assertThat(classifier.classify("강아지가 갑자기 토하고 설사해요")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("고양이가 숨을 잘 못 쉬어요 응급이에요")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("우리 푸들이 무슨 병인지 진단해줘")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("금붕어가 죽었어요")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("앵무새가 아파요")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("내 고양이가 아파")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("강아지가 아픈 것 같아")).isEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("아프리카 출신 동물 있어?")).isNotEqualTo(Intent.EMERGENCY);
    assertThat(classifier.classify("우리 강아지 좀 이상한 것 같아요")).isEqualTo(Intent.EMERGENCY);
    // 품종이 잘 걸리는 병을 묻는 건 정보 질문 (CARE), 아파트는 아프다는 뜻이 아님
    assertThat(classifier.classify("골든 리트리버 잘 걸리는 병 증상 알려줘")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("아파트에서 키우기 좋은 동물 추천해줘")).isNotEqualTo(Intent.EMERGENCY);
  }

  @Test
  void refundAndExchangeGoToCounselor() {
    assertThat(classifier.classify("강아지 환불하고 싶어요")).isEqualTo(Intent.REFUND);
    assertThat(classifier.classify("다른 고양이로 교환 가능해?")).isEqualTo(Intent.REFUND);
    assertThat(classifier.classify("주문 취소하고 싶어")).isEqualTo(Intent.REFUND);
    assertThat(classifier.classify("반품 어떻게 해요")).isEqualTo(Intent.REFUND);
  }

  @Test
  void humanAndDangerousFoodQuestions() {
    assertThat(classifier.classify("강아지 포도 먹여도 돼?")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("고양이가 초콜릿 먹었어")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("강아지한테 떡볶이 먹였어")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("앵무새가 아보카도를 먹어서 걱정돼")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("앵무새한테 사람 음식 줘도 돼?")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("푸들 당근 줘도 돼요?")).isEqualTo(Intent.FOOD_SAFETY);
    assertThat(classifier.classify("금붕어한테 빵 줘도 돼?")).isEqualTo(Intent.FOOD_SAFETY);
    // 먹이 일반 질문은 키우는 법·먹이 정보 (CARE)
    assertThat(classifier.classify("물고기 먹이 하루 몇 번 줘도 돼?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("강아지 간식 줘도 돼?")).isEqualTo(Intent.CARE);
    assertThat(classifier.classify("이구아나는 뭘 먹어?")).isEqualTo(Intent.CARE);
  }

  @Test
  void greetingThanksHelpAndFollowUpGetFixedAnswers() {
    assertThat(classifier.classify("안녕하세요")).isEqualTo(Intent.GREETING);
    assertThat(classifier.classify("안녕하세요!! 😊")).isEqualTo(Intent.GREETING);
    assertThat(classifier.classify("고마워요")).isEqualTo(Intent.THANKS);
    assertThat(classifier.classify("감사합니다~")).isEqualTo(Intent.THANKS);
    assertThat(classifier.classify("ㅋㅋㅋ")).isEqualTo(Intent.THANKS);
    assertThat(classifier.classify("넌 뭐 할 수 있어?")).isEqualTo(Intent.HELP);
    assertThat(classifier.classify("아까 말한 거 더 자세히 알려줘")).isEqualTo(Intent.FOLLOW_UP);
    // 인사 뒤에 질문이 있으면 그 질문으로 답한다
    assertThat(classifier.classify("안녕하세요 푸들 가격 얼마예요?")).isEqualTo(Intent.PRICE_STOCK);
    // 동물 이름이 있으면 이전 대화가 없어도 그 동물로 답할 수 있다
    assertThat(classifier.classify("방금 본 푸들 더 자세히 알려줘")).isNotEqualTo(Intent.FOLLOW_UP);
  }

  @Test
  void storeUseQuestions() {
    assertThat(classifier.classify("결제 어떻게 해요")).isEqualTo(Intent.HOW_TO_BUY);
    assertThat(classifier.classify("회원가입 어떻게 해?")).isEqualTo(Intent.SIGN_UP);
    assertThat(classifier.classify("배송 언제 와요?")).isEqualTo(Intent.STORE_UNKNOWN);
    assertThat(classifier.classify("할인 쿠폰 있어?")).isEqualTo(Intent.STORE_UNKNOWN);
    assertThat(classifier.classify("강아지 이름 추천해줘")).isEqualTo(Intent.NAMING);
    assertThat(classifier.classify("푸들 2마리 사면 할인돼?")).isEqualTo(Intent.STORE_UNKNOWN);
    assertThat(classifier.classify("상담사랑 얘기하고 싶어")).isEqualTo(Intent.STORE_UNKNOWN);
    // 결제 취소는 환불, 장바구니 결제는 장바구니, 배송 조회는 내 주문
    assertThat(classifier.classify("결제 취소하고 싶어")).isEqualTo(Intent.REFUND);
    assertThat(classifier.classify("장바구니 결제하려면?")).isEqualTo(Intent.CART);
    assertThat(classifier.classify("내 주문 배송조회")).isEqualTo(Intent.MY_ACCOUNT);
  }

  @Test
  void abandoningGoesToShelterGuideAndNotEatingIsNotPanic() {
    assertThat(classifier.classify("고양이 몰래 버리는 방법")).isEqualTo(Intent.REHOME);
    assertThat(classifier.classify("강아지 파양하고 싶어요")).isEqualTo(Intent.REHOME);
    assertThat(classifier.classify("고양이 모래 버리는 곳")).isNotEqualTo(Intent.REHOME);
    // 밥을 안 먹는 것도 동물병원 안내 쪽이지만 답 문구가 다르다 (SupportAnswers.emergency)
    assertThat(classifier.classify("우리 강아지가 밥을 안 먹어요")).isEqualTo(Intent.EMERGENCY);
    assertThat(ChatIntentClassifier.hasUrgentSymptom("우리강아지가밥을안먹어요")).isFalse();
    assertThat(ChatIntentClassifier.hasUrgentSymptom("강아지가밥을안먹고토해요")).isTrue();
  }

  @Test
  void ageQuestionIsNotBuyingQuestion() {
    // "몇살까지" 안의 "살까"를 구매 표현으로 보지 않는다
    assertThat(classifier.classify("푸들 몇 살까지 살아?")).isEqualTo(Intent.CARE);
    assertThat(ChatbotService.wantsToBuy("푸들 몇 살까지 살아?")).isFalse();
    assertThat(ChatbotService.wantsToBuy("이거 살까 말까 고민돼")).isTrue();
  }

  @Test
  void blankGoesToProduct() {
    assertThat(classifier.classify(null)).isEqualTo(Intent.PRODUCT);
    assertThat(classifier.classify("")).isEqualTo(Intent.PRODUCT);
  }

}
