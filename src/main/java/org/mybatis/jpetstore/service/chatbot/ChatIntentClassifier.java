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

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/**
 * 사용자 질문을 보고 어느 기능(상품 상담 / 퀴즈 안내 / 구매자 후기 질문 / 가격·남은 수량 / 키우는 법·먹이·특징·병)으로 보낼지 정한다.
 * <p>
 * 키워드 규칙 기반이라 API 호출이 없고 결과가 예측 가능하다. 키워드에 걸리지 않으면 상품 상담으로 보낸다. 규칙으로 부족해지면 의도 예시 문장을 임베딩해 두고 질문과의 유사도로 분류하는 방식으로 바꿀 수
 * 있다.
 */
@Service
public class ChatIntentClassifier {

  public enum Intent {
    /** 상품 추천/상담 (기본값). */
    PRODUCT,
    /** 퀴즈 안내 (장바구니 결제 시 동물별 3~4문제, /quiz). */
    QUIZ,
    /** 구매자 후기 질문. */
    REVIEW,
    /** 가격/남은 수량 질문 → 품목별 가격, 수량을 알려주고 장바구니에 담을지 묻는다. */
    PRICE_STOCK,
    /** 동물 종류별 키우는 법 / 먹이 / 특징 / 잘 걸리는 병. 동물을 특정하지 못하면 상품 추천으로 넘어간다. */
    CARE,
    /** 로그인한 사용자 본인의 구매 내역 / 계정 정보. */
    MY_ACCOUNT,
    /** 장바구니에 담은 내역 (로그인 전/후로 안내가 다르다). */
    CART,
    /** 병 진단 / 증상 / 응급 / 죽음 → 동물병원, 수의사 상담 안내만 (상품 추천 없음). */
    EMERGENCY,
    /** 환불 / 교환 / 반품 → 상담사 전화 연결 안내. */
    REFUND,
    /** 사람 음식 / 위험한 음식을 먹여도 되는지, 먹었을 때 ({@link PetFoodSafety}). */
    FOOD_SAFETY,
    /** 버리기 / 파양 → 새 가족 찾기, 동물보호센터 안내. */
    REHOME,
    /** "안녕하세요"만 있는 인사. */
    GREETING,
    /** "고마워요", "ㅋㅋㅋ"만 있는 말. */
    THANKS,
    /** "넌 뭐 할 수 있어?" → 챗봇이 할 수 있는 일. */
    HELP,
    /** "아까 말한 거" → 이전 대화를 기억하지 못한다는 안내. */
    FOLLOW_UP,
    /** 결제·주문 방법 → 로그인, 장바구니, 결제(퀴즈) 순서 안내. */
    HOW_TO_BUY,
    /** 반려동물 이름 추천 → 도와드리기 어렵다는 한 문장 (상품 소개 없음). */
    NAMING,
    /** 회원가입 방법. */
    SIGN_UP,
    /** 배송 일정, 할인, 쿠폰처럼 챗봇이 정보를 갖고 있지 않은 가게 이용 질문 → 고객센터 안내 (지어내지 않는다). */
    STORE_UNKNOWN
  }

  /**
   * 응급 상황이나 지금 아픈 증상을 말하는 표현. 이런 질문에는 동물 정보나 상품 추천 대신 동물병원으로 안내한다. "아파트"처럼 다른 낱말 안에 들어 있는 경우를 피하려고 활용형으로 적는다.
   */
  private static final List<String> EMERGENCY_KEYWORDS = List.of("응급", "위급", "위독", "죽었", "죽어", "죽을", "죽음", "죽은", "사망",
      "무지개다리", "숨을안쉬", "숨이멎", "호흡곤란", "숨을못", "숨을잘못", "숨쉬기힘", "헐떡", "경련", "발작", "쓰러", "기절", "의식이없", "피를", "피가나", "피가났",
      "출혈", "혈변", "혈뇨", "토해", "토했", "토를", "구토", "설사", "기침", "열이나", "열이있", "아파요", "아파해", "아파하", "아파서", "아픈것같", "아픈거같",
      "아픈가", "아픈데", "다쳤", "다친", "골절", "부러졌", "절뚝", "절룩", "마비", "못걸", "못일어", "기운이없", "축처", "중독", "독을");

  /** 밥을 안 먹는다는 말. 다른 응급 증상 없이 이것만 있으면 지켜볼 점과 병원에 갈 때를 알려준다 ({@link SupportAnswers#emergency}). */
  static final List<String> APPETITE_KEYWORDS = List.of("밥을안먹", "밥안먹", "밥을잘안먹", "밥을못먹", "사료를안먹", "사료안먹", "먹이를안먹",
      "먹이안먹", "아무것도안먹", "먹지않아", "식욕이없", "입맛이없");

  /** 진단을 묻는 표현. "잘 걸리는 병 증상" 같은 품종 정보 질문은 키우는 법·병 정보(CARE)로 둔다. */
  private static final List<String> DIAGNOSIS_KEYWORDS = List.of("진단", "증상", "무슨병", "어디가아", "병에걸린", "병걸린", "병인가", "병인지",
      "아픈건가");

  /** "잘 걸리는 병", "유전병"처럼 품종 정보를 묻는 말. */
  private static final List<String> BREED_HEALTH_WORDS = List.of("잘걸리", "걸리기쉬", "걸리는병", "흔한병", "유전", "주의할병", "조심할병");

  private static final List<String> REFUND_KEYWORDS = List.of("환불", "교환", "반품", "주문취소", "결제취소", "구매취소", "취소하고싶", "돌려보내",
      "되돌려", "refund", "exchange");

  /** 버리기 / 파양. "모래 버리기"처럼 다른 뜻과 섞이지 않게 활용형으로 적는다. */
  private static final List<String> REHOME_KEYWORDS = List.of("파양", "몰래버", "갖다버", "내다버", "버리는방법", "버리는법", "버리고싶", "버리려",
      "버릴까", "버려야", "유기하", "유기해", "유기할", "못키우겠", "더이상못키", "더는못키", "키울수없게", "새가족찾", "새주인");

  /** 인사, 감사, 웃음. 질문 전체가 이 말들뿐일 때만 정해진 문구로 답한다 ("안녕하세요 푸들 가격은?"은 가격 질문). */
  private static final List<String> GREETING_WORDS = List.of("안녕하세요", "안녕하십니까", "안녕", "반갑습니다", "반가워요", "반가워", "하이",
      "헬로", "hello", "hi", "hey", "처음뵙겠습니다", "저기요", "챗봇");
  private static final List<String> THANKS_WORDS = List.of("감사합니다", "감사해요", "감사드려요", "감사", "고맙습니다", "고마워요", "고마워", "땡큐",
      "thankyou", "thanks", "thx", "최고", "짱");

  private static final List<String> HELP_KEYWORDS = List.of("뭐할수있", "뭘할수있", "무엇을할수있", "뭐해줄수있", "뭘해줄수있", "무엇을해줄수",
      "뭐도와줄수", "뭘도와줄수", "무엇을도와", "뭐물어볼수", "뭘물어볼수", "무엇을물어볼수", "뭐물어봐야", "할수있는게뭐", "할수있는일", "넌누구", "너는누구", "누구세요",
      "챗봇사용법", "챗봇어떻게써", "챗봇어떻게사용", "도움말", "기능이뭐", "무슨기능", "어떤기능", "whatcanyoudo", "help");

  /** 이전 대화를 가리키는 말 (대화를 기억하지 않는다). 동물 이름이 함께 있으면 그 동물 질문으로 답한다. */
  private static final List<String> FOLLOW_UP_KEYWORDS = List.of("아까", "방금", "이전대화", "앞에서말", "위에서말", "전에말", "앞에말한",
      "위에말한", "아까말한", "말한거", "말한것", "말씀하신거", "말씀하신것", "그거더", "그것더");

  private static final List<String> HOW_TO_BUY_KEYWORDS = List.of("결제", "구매방법", "구매하는방법", "구매하는법", "구매어떻게", "어떻게구매",
      "주문방법", "주문하는방법", "주문하는법", "주문어떻게", "어떻게주문", "입양방법", "입양절차", "입양하는방법", "입양하려면어떻게", "분양방법", "분양절차", "checkout");

  private static final List<String> NAMING_KEYWORDS = List.of("이름추천", "이름지어", "이름짓", "이름뭐로", "이름뭘로", "이름뭐가좋", "이름좀",
      "작명");

  private static final List<String> SIGN_UP_KEYWORDS = List.of("회원가입", "가입하", "가입방법", "가입어떻게", "계정만들", "아이디만들",
      "signup", "register");

  /** 챗봇이 실제 정보를 갖고 있지 않은 것들. "배송상태", "배송조회"는 내 주문 질문(MY_ACCOUNT)으로 먼저 간다. */
  private static final List<String> STORE_UNKNOWN_KEYWORDS = List.of("배송", "택배", "언제와", "언제도착", "도착하", "할인", "쿠폰", "적립",
      "포인트", "세일", "이벤트", "프로모션", "멤버십", "상담사", "상담원", "사장님", "직원", "고객센터", "전화번호", "사람이랑얘기", "사람이랑대화", "coupon",
      "discount", "delivery", "shipping");

  /** "퀴즈"라는 말이 있을 때만 퀴즈 안내. "강아지 테스트", "고양이 병 진단"처럼 다른 말로는 퀴즈로 보내지 않는다. */
  private static final List<String> QUIZ_KEYWORDS = List.of("퀴즈", "quiz");

  private static final List<String> REVIEW_KEYWORDS = List.of("후기", "리뷰", "review", "구매평", "상품평", "사용기", "평점", "별점",
      "구매자", "구매한사람", "산사람", "키워본사람", "키워보신", "써본", "써보신");

  /** "얼마"는 "얼마나 커요?"와 구분하려고 따로 본다. */
  private static final List<String> PRICE_STOCK_KEYWORDS = List.of("가격", "값", "재고", "수량", "남았", "남은", "남아있", "몇마리",
      "품절", "price", "stock", "howmuch");

  /** "내/제" 같은 본인을 가리키는 말과 함께 써야 하는 것들 위주로 둔다 ("구매한 사람 후기"는 후기 질문). */
  private static final List<String> MY_ACCOUNT_KEYWORDS = List.of("주문내역", "구매내역", "주문이력", "구매이력", "구매기록", "주문기록", "내주문",
      "제주문", "나의주문", "내가주문", "제가주문", "주문했던", "주문한거", "주문한것", "내가산", "제가산", "내가구매", "제가구매", "구매했던", "샀던", "주문상태", "배송상태",
      "배송조회", "주문번호", "결제내역", "결제기록", "결제한", "내정보", "나의정보", "제정보", "내계정", "제계정", "계정정보", "회원정보", "내주소", "제주소", "내이메일",
      "제이메일", "내연락처", "제연락처", "내전화", "제전화", "내프로필", "제프로필", "myorder", "orderhistory");

  /**
   * "내가 뭘 샀어?", "제가 뭐뭐 구매했어요?", "언제 주문했지?"처럼 본인이 산 것을 묻는 말. "강아지 샀어요, 어떻게 키워요?"(키우는 법 질문)와 "어떤 강아지를 샀으면 좋겠어?"(추천)와 헷갈리지
   * 않게, 무엇·언제를 묻는 말과 함께 있거나 "내가/제가"로 시작하는 과거형만 본다.
   */
  private static final Pattern MY_PURCHASE = Pattern
      .compile("(뭐|뭘|무엇|무얼|어떤거|어떤걸|어떤것|언제|몇번|몇개|몇마리|얼마)[가-힣]{0,6}?(구매했|구입했|주문했|샀)(?!으면)"
          + "|(내가|제가|나는|저는)[가-힣]{0,8}?(구매했|구입했|주문했|샀)(?!으면)");

  private static final List<String> CART_KEYWORDS = List.of("장바구니", "카트", "cart");

  /** "푸들 장바구니에 담아줘"는 내역이 아니라 담고 싶다는 뜻 → 가격/수량과 [장바구니 담기] 버튼을 보여준다. */
  private static final List<String> ADD_TO_CART_WORDS = List.of("담아줘", "담아주세요", "넣어줘", "넣어주세요", "담을래", "담고싶");

  /** "왜 키우기 좋아?", "장점이 뭐야?" → 동물 특징을 근거로 이유를 답한다 (키우는 법·특징 질문으로 처리). */
  static final List<String> REASON_WORDS = List.of("왜", "이유", "장점", "어째서", "좋은점");

  /**
   * "아파", "아프다", "아픈 것 같아"처럼 지금 아프다는 말. "아파트", "아프리카"는 빼고, "잘 아픈 품종"처럼 품종 정보를 묻는 말도 뺀다.
   */
  private static final Pattern SICK = Pattern
      .compile("아파(?!트)|아프(?!리카)|아픈|아팠|아퍼|앓|힘이없|상태가이상|이상한것같|이상한거같|이상해보|평소와다르|평소랑다르|평소같지않");

  public Intent classify(String message) {
    if (message == null) {
      return Intent.PRODUCT;
    }
    String normalized = message.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    // 아프거나 위급한 상황이 가장 먼저: 챗봇이 판단하지 않고 동물병원으로 안내한다
    if (isEmergency(normalized)) {
      return Intent.EMERGENCY;
    }
    if (containsAny(normalized, REHOME_KEYWORDS)) {
      return Intent.REHOME;
    }
    if (containsAny(normalized, REFUND_KEYWORDS)) {
      return Intent.REFUND;
    }
    // 인사, 감사, 기능 질문, 이전 대화 질문은 Claude 없이 정해진 문구로 답한다
    if (onlyWordsFrom(normalized, GREETING_WORDS)) {
      return Intent.GREETING;
    }
    if (onlyWordsFrom(normalized, THANKS_WORDS) || onlyLaughter(normalized)) {
      return Intent.THANKS;
    }
    if (containsAny(normalized, HELP_KEYWORDS)) {
      return Intent.HELP;
    }
    if (containsAny(normalized, FOLLOW_UP_KEYWORDS) && !mentionsAnimal(normalized)) {
      return Intent.FOLLOW_UP;
    }
    if (containsAny(normalized, CART_KEYWORDS)) {
      return containsAny(normalized, ADD_TO_CART_WORDS) ? Intent.PRICE_STOCK : Intent.CART;
    }
    // 본인 구매 내역/정보 질문이 가장 구체적이라 먼저 본다 ("내가 산 푸들 퀴즈 결과" → 내 구매 내역)
    if (asksMyAccount(normalized)) {
      return Intent.MY_ACCOUNT;
    }
    // 후기를 먼저 본다: "퀴즈 후기 알려줘" 같은 질문은 후기 질문으로 보는 게 자연스럽다
    if (containsAny(normalized, REVIEW_KEYWORDS)) {
      return Intent.REVIEW;
    }
    if (containsAny(normalized, QUIZ_KEYWORDS)) {
      return Intent.QUIZ;
    }
    if (containsAny(normalized, NAMING_KEYWORDS)) {
      return Intent.NAMING;
    }
    if (containsAny(normalized, SIGN_UP_KEYWORDS)) {
      return Intent.SIGN_UP;
    }
    if (containsAny(normalized, HOW_TO_BUY_KEYWORDS)) {
      return Intent.HOW_TO_BUY;
    }
    if (containsAny(normalized, STORE_UNKNOWN_KEYWORDS)) {
      return Intent.STORE_UNKNOWN;
    }
    if (PetFoodSafety.isFoodSafetyQuestion(normalized)) {
      return Intent.FOOD_SAFETY;
    }
    // "고양이 적정 온도 얼마야?", "습도 몇으로 맞춰?"는 가격이 아니라 온도·습도 질문 ("재고", "가격"이 함께 있으면 가격/수량)
    if (PetCareService.asksClimate(normalized) && !containsAny(normalized, PRICE_STOCK_KEYWORDS)) {
      return Intent.CARE;
    }
    // "핀치 몇 마리 키워야 해?"는 남은 수량이 아니라 함께 키울 마리 수 질문
    String priceText = containsAny(normalized, "키우", "키워", "키울", "같이", "함께") ? normalized.replace("몇마리", "")
        : normalized;
    if (containsAny(priceText, PRICE_STOCK_KEYWORDS) || priceText.replace("얼마나", "").contains("얼마")) {
      return Intent.PRICE_STOCK;
    }
    if (containsAny(normalized, PetCareService.INTENT_KEYWORDS) || containsAny(normalized, REASON_WORDS)
        || PetCareService.mentionsCancer(message)) {
      return Intent.CARE;
    }
    return Intent.PRODUCT;
  }

  /** 본인 구매 내역/정보 질문인지. "내가 산책을 얼마나 시켜야 해?"의 "내가산"은 구매가 아니다. */
  private static boolean asksMyAccount(String normalized) {
    String text = normalized.replace("산책", "");
    if (containsAny(text, MY_ACCOUNT_KEYWORDS)) {
      return true;
    }
    // "제가 강아지 샀는데 어떻게 키워요?"는 키우는 법 질문
    return MY_PURCHASE.matcher(text).find() && !containsAny(text, PetCareService.INTENT_KEYWORDS);
  }

  private static boolean isEmergency(String normalized) {
    return hasUrgentSymptom(normalized) || containsAny(normalized, APPETITE_KEYWORDS);
  }

  /** 밥을 안 먹는 것 말고 바로 병원에 가야 하는 증상, 진단 요청, 죽음이 있는지 (공백을 지운 소문자 문장). */
  static boolean hasUrgentSymptom(String normalized) {
    boolean breedInfo = containsAny(normalized, BREED_HEALTH_WORDS);
    return containsAny(normalized, EMERGENCY_KEYWORDS)
        || !breedInfo && (containsAny(normalized, DIAGNOSIS_KEYWORDS) || SICK.matcher(normalized).find());
  }

  /** 문장 부호, 이모지, ㅋㅎㅠ 등을 빼면 주어진 낱말들만 남는지. 예) "안녕하세요!!", "감사합니다~ 😊" */
  private static boolean onlyWordsFrom(String normalized, List<String> words) {
    String rest = normalized.replaceAll("[^\\p{IsHangul}\\p{IsAlphabetic}\\p{IsDigit}]", "").replaceAll("[ㄱ-ㅎㅏ-ㅣ]", "");
    if (rest.isEmpty()) {
      return false;
    }
    for (String word : words) {
      rest = rest.replace(word, "");
    }
    // "요", "용", "여" 같은 말끝만 남은 경우도 인사로 본다
    return rest.replaceAll("[요용여유]", "").isEmpty();
  }

  /** "ㅋㅋㅋ", "ㅎㅎ", "ㅠㅠ", "^^" 처럼 웃음·감정 표현만 있는지. */
  private static boolean onlyLaughter(String normalized) {
    return normalized.matches("[ㅋㅎㅠㅜㄷ^~!.?;:)(\\-_]+|(하하|호호|헤헤|히히|크크|lol)+[!.~]*");
  }

  private static boolean mentionsAnimal(String normalized) {
    return !KoreanProductNames.findMentionedCategories(normalized).isEmpty()
        || KoreanProductNames.mentionsKoreanName(normalized);
  }

}
