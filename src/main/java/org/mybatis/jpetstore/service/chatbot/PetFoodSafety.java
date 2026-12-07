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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * "강아지 포도 먹여도 돼?", "고양이가 초콜릿 먹었어" 같은 사람 음식 / 위험한 음식 질문에 답한다.
 * <p>
 * 동물 종류별로 위험한 음식과 조금은 괜찮은 음식을 공개 자료에서 찾아 정리했다 (2026-12 기준, 출처는 답변 아래 링크):
 * <ul>
 * <li>개·고양이: ASPCA Animal Poison Control "People Foods to Avoid Feeding Your Pets"</li>
 * <li>새: University of Illinois College of Veterinary Medicine, Lafeber</li>
 * <li>물고기: RSPCA, Petco</li>
 * <li>이구아나: VCA Animal Hospitals</li>
 * <li>뱀: {@link PetCareGuide} 의 방울뱀 출처</li>
 * </ul>
 * Claude 를 거치지 않는 정해진 답이라 결과가 예측 가능하다. 해로운 음식을 이미 먹었다면 가까운 동물병원으로 가라고 안내한다.
 */
final class PetFoodSafety {

  /** 먹이 정보를 묶는 동물 무리. */
  enum Group {
    DOGS("강아지"), CATS("고양이"), BIRDS("새"), FISH("물고기"), IGUANA("이구아나"), SNAKE("뱀");

    final String label;

    Group(String label) {
      this.label = label;
    }
  }

  /** 위험한 순서: TOXIC(먹이면 안 됨) > CAUTION(주지 않는 게 좋음) > SAFE(조금은 괜찮음). */
  enum Level {
    SAFE("⭕ 조금은 괜찮아요"), CAUTION("⚠️ 주지 않는 게 좋아요"), TOXIC("❌ 먹이면 안 돼요");

    final String label;

    Level(String label) {
      this.label = label;
    }
  }

  static final class Verdict {
    final Level level;
    final String reason;

    Verdict(Level level, String reason) {
      this.level = level;
      this.reason = reason;
    }
  }

  /** 음식 하나 (질문에서 찾는 말, 동물 무리별 판단). */
  static final class Food {
    final String name;
    final List<String> keywords;
    final Map<Group, Verdict> verdicts = new EnumMap<>(Group.class);

    Food(String name, List<String> keywords) {
      this.name = name;
      this.keywords = keywords;
    }

    Food is(Level level, String reason, Group... groups) {
      for (Group group : groups) {
        verdicts.put(group, new Verdict(level, reason));
      }
      return this;
    }
  }

  private static final List<Food> FOODS = new ArrayList<>();

  private static Food food(String name, String... keywords) {
    Food food = new Food(name, List.of(keywords));
    FOODS.add(food);
    return food;
  }

  static {
    Group dogs = Group.DOGS;
    Group cats = Group.CATS;
    Group birds = Group.BIRDS;
    Group iguana = Group.IGUANA;

    // ---- 위험한 음식 ----
    food("초콜릿", "초콜릿", "초코", "코코아", "카카오").is(Level.TOXIC, "테오브로민 성분이 구토, 떨림, 경련, 심장 이상을 일으킬 수 있어요.", dogs, cats,
        birds);
    food("카페인(커피·차)", "커피", "카페인", "녹차", "홍차", "에너지드링크", "콜라").is(Level.TOXIC, "심장이 빨리 뛰고 떨림, 경련이 생길 수 있어요.", dogs,
        cats, birds);
    food("포도·건포도", "포도", "건포도", "샤인머스캣").is(Level.TOXIC, "적은 양으로도 급성 신부전이 생길 수 있어요.", dogs, cats);
    food("양파·마늘·파", "양파", "마늘", "대파", "쪽파", "부추").is(Level.TOXIC, "적혈구를 망가뜨려 빈혈을 일으킬 수 있어요 (익혀도 위험해요).", dogs, cats,
        birds);
    food("자일리톨", "자일리톨", "무설탕", "껌").is(Level.TOXIC, "혈당이 갑자기 떨어지고 간이 손상될 수 있어요.", dogs, cats, birds);
    food("마카다미아", "마카다미아").is(Level.TOXIC, "기운 없음, 구토, 떨림, 고열을 일으킬 수 있어요.", dogs);
    food("술", "술을", "술먹", "술마", "맥주", "소주", "와인", "막걸리", "위스키", "알코올", "알콜").is(Level.TOXIC,
        "몸집이 작아 아주 적은 양으로도 알코올 중독이 될 수 있어요.", Group.values());
    food("아보카도", "아보카도").is(Level.TOXIC, "퍼신(persin) 성분이 심장과 호흡에 치명적일 수 있어요.", birds)
        .is(Level.TOXIC, "이구아나에게 해로운 성분이 있어 주면 안 돼요.", iguana).is(Level.CAUTION, "구토나 설사를 일으킬 수 있어요.", dogs, cats);
    food("빵 반죽(이스트)", "빵반죽", "생반죽", "이스트", "효모").is(Level.TOXIC, "배 속에서 부풀어 오르고 알코올이 생겨 위험해요.", dogs, cats);
    food("뼈", "뼈").is(Level.TOXIC, "익힌 뼈는 날카롭게 쪼개져 목이나 장을 다치게 할 수 있어요.", dogs, cats);
    food("버섯", "버섯").is(Level.TOXIC, "일부 버섯은 소화 장애와 간 손상을 일으킬 수 있어요.", birds);
    food("과일 씨", "사과씨", "체리씨", "복숭아씨", "살구씨", "자두씨", "과일씨").is(Level.TOXIC, "씨에 시안화물 성분이 들어 있어요.", birds)
        .is(Level.CAUTION, "씨에 시안화물 성분이 있고 목에 걸릴 수 있어요.", dogs, cats);
    food("가지·대황", "가지를", "가지줘", "가지먹", "가지볶음", "가지나물", "구운가지", "대황", "루바브").is(Level.TOXIC,
        "이구아나에게 해로운 성분이 있어 주면 안 돼요.", iguana);

    // ---- 주지 않는 게 좋은 음식 ----
    food("우유·유제품", "우유", "치즈", "아이스크림", "유제품", "요거트", "요구르트", "생크림").is(Level.CAUTION, "젖당을 잘 소화하지 못해 설사를 할 수 있어요.",
        dogs, cats, birds);
    food("짜고 양념한 음식", "소금", "과자", "감자칩", "팝콘", "라면", "짠음식", "젓갈", "햄", "소시지", "김치", "치킨", "피자", "떡볶이", "족발", "삼겹살")
        .is(Level.CAUTION, "소금과 양념(양파·마늘 등)이 많아 구토·설사, 심하면 염분 중독이 생길 수 있어요.", dogs, cats)
        .is(Level.TOXIC, "몸집이 작아 소금이 조금만 많아도 위험해요.", birds);
    food("날고기·날달걀", "날고기", "생고기", "날달걀", "생달걀", "날계란", "생계란", "육회", "생선회").is(Level.CAUTION,
        "살모넬라·대장균 같은 세균에 감염될 수 있어요.", dogs, cats);
    food("시금치", "시금치").is(Level.CAUTION, "옥살산이 칼슘 흡수를 막아요. 가끔 조금만 주세요.", iguana);
    food("고기·동물성 먹이", "고기", "달걀", "계란", "개사료", "강아지사료", "고양이사료", "귀뚜라미", "밀웜").is(Level.CAUTION,
        "초식동물이라 동물성 단백질이 신장에 부담을 줘요.", iguana);

    // ---- 조금은 괜찮은 음식 ----
    food("당근", "당근").is(Level.SAFE, "씻어서 잘게 잘라 간식으로 조금 주세요.", dogs, birds, iguana);
    food("껍질콩(그린빈)", "그린빈", "껍질콩").is(Level.SAFE, "양념 없이 익혀서 조금 주세요.", dogs);
    food("단호박", "단호박", "호박").is(Level.SAFE, "양념 없이 익혀서 조금 주세요.", dogs, cats, iguana);
    food("익힌 닭고기", "닭가슴살", "삶은닭", "익힌닭", "닭고기").is(Level.SAFE, "뼈와 껍질을 빼고 양념 없이 익혀서 조금 주세요.", dogs, cats);
    food("브로콜리", "브로콜리").is(Level.SAFE, "깨끗이 씻어 조금 주세요.", birds);
    food("사과(씨 제거)", "사과").is(Level.SAFE, "씨와 심을 빼고 조금 주세요.", dogs, birds);
    food("잎채소", "케일", "민들레", "청경채", "콜라드").is(Level.SAFE, "칼슘이 많은 잎채소는 주식으로 좋아요.", iguana);
  }

  /** 사람 음식 전반을 가리키는 말. */
  private static final List<String> HUMAN_FOOD_WORDS = List.of("사람음식", "사람이먹는", "사람밥", "사람간식", "우리가먹는", "음식", "먹다남은",
      "반찬", "남은음식", "빵", "과자", "라면", "치킨", "피자", "햄버거", "케이크", "아이스크림", "소시지", "김치", "족발", "튀김", "국물", "짜장", "떡");

  /** 먹여도 되는지 묻거나, 이미 먹었다는 말. */
  private static final List<String> EAT_WORDS = List.of("먹여", "먹였", "먹어도", "먹었", "먹어서", "먹으면", "먹이면", "먹어버", "먹어요",
      "먹나요", "먹을수", "먹어?", "먹니", "삼켰", "삼켜", "주워먹", "줘도", "주어도", "주면", "줬", "주었", "급여");

  /** 이미 먹었다는 말. */
  private static final List<String> ATE_WORDS = List.of("먹였", "먹었", "먹어버", "삼켰", "주워먹", "줬", "주었", "먹어서");

  /** 동물 무리별 "이런 사료·먹이가 좋아요" (품목 정보가 없을 때) 와 출처. */
  private static final Map<Group, String> GOOD_FOOD = new EnumMap<>(Group.class);
  private static final Map<Group, List<ChatLink>> SOURCES = new EnumMap<>(Group.class);

  static {
    ChatLink aspca = src("ASPCA Animal Poison Control",
        "https://www.aspca.org/pet-care/aspca-poison-control/people-foods-avoid-feeding-your-pets");
    GOOD_FOOD.put(Group.DOGS, "나이와 몸 크기에 맞는 강아지 전용 종합 사료가 주식이에요. 간식은 당근, 익힌 단호박, 양념 없이 삶은 닭가슴살(뼈 제거)을 조금씩 주면 좋아요.");
    SOURCES.put(Group.DOGS, List.of(aspca));
    GOOD_FOOD.put(Group.CATS, "고양이는 육식동물이라 고양이 전용 종합 사료(습식·건식)가 주식이에요. 간식은 양념 없이 익힌 닭고기를 조금 주는 정도가 좋아요.");
    SOURCES.put(Group.CATS, List.of(aspca));
    GOOD_FOOD.put(Group.BIRDS, "새 전용 펠릿이나 씨앗 사료를 주식으로, 깨끗이 씻은 신선한 채소와 과일(씨 제거)을 조금 곁들이면 좋아요.");
    SOURCES.put(Group.BIRDS,
        List.of(
            src("University of Illinois Vet Med",
                "https://vetmed.illinois.edu/pet-health-columns/bad-for-birds-prevent-poisoning-in-avian-pets/"),
            src("Lafeber", "https://lafeber.com/pet-birds/foods-toxic-pet-birds/")));
    GOOD_FOOD.put(Group.FISH, "물고기 전용 사료(플레이크·펠릿)를 몇 분 안에 다 먹을 만큼만 주세요. 빵이나 밥 같은 사람 음식은 소화가 안 되고, 남은 먹이는 물을 더럽혀요.");
    SOURCES.put(Group.FISH, List.of(src("RSPCA", "https://www.rspca.org.uk/adviceandwelfare/pets/fish/diet"), src(
        "Petco",
        "https://www.petco.com/pet-education/fish/food-nutrition/why-overfeeding-fish-is-a-problem-and-how-to-avoid-it")));
    GOOD_FOOD.put(Group.IGUANA,
        "이구아나는 초식동물이라 칼슘이 많은 잎채소(케일, 콜라드, 민들레 잎 등)를 주식으로, 단호박·당근 같은 채소를 곁들이면 좋아요. 동물성 먹이는 주지 마세요.");
    SOURCES.put(Group.IGUANA,
        List.of(src("VCA Animal Hospitals", "https://vcahospitals.com/know-your-pet/iguanas-feeding")));
    GOOD_FOOD.put(Group.SNAKE, "뱀에게는 몸 크기에 맞는 먹이용 쥐(냉동 후 해동한 것)만 주세요. 사람 음식은 주지 마세요.");
    PetCareGuide.Entry snake = PetCareGuide.of("RP-SN-01");
    SOURCES.put(Group.SNAKE, snake == null ? List.of() : snake.sources);
  }

  private PetFoodSafety() {
  }

  private static ChatLink src(String label, String url) {
    return new ChatLink("출처: " + label, url);
  }

  private static String normalize(String text) {
    return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
  }

  /** 사람 음식 / 특정 음식을 먹여도 되는지, 또는 먹었다는 질문인가. 먹는다는 말과 음식이 함께 있어야 한다 ("푸들 사료 추천"은 아님). */
  static boolean isFoodSafetyQuestion(String question) {
    String normalized = normalize(question);
    return containsAny(normalized, EAT_WORDS)
        && (!foodsIn(normalized).isEmpty() || containsAny(normalized, HUMAN_FOOD_WORDS));
  }

  /** 질문에 나온 음식. */
  static List<Food> foodsIn(String normalized) {
    // 음식 이름이 들어 있는 동물 이름은 지우고 본다 ("물고기"의 "고기", "햄스터"의 "햄")
    for (String word : ANIMAL_WORDS_WITH_FOOD) {
      normalized = normalized.replace(word, " ");
    }
    List<Food> found = new ArrayList<>();
    for (Food food : FOODS) {
      if (containsAny(normalized, food.keywords)) {
        found.add(food);
      }
    }
    return found;
  }

  private static final List<String> ANIMAL_WORDS_WITH_FOOD = List.of("물고기", "햄스터");

  /** 동물 이름이 들어 있는 음식 이름. */
  private static final List<String> FOOD_WORDS_WITH_ANIMAL = List.of("강아지사료", "개사료", "고양이사료");

  /** 동물 이름을 찾을 때 쓰는 질문: "이구아나에게 강아지 사료"의 "강아지"를 먹이려는 동물로 보지 않게 지운다. */
  static String withoutFoodWords(String question) {
    String text = normalize(question);
    for (String word : FOOD_WORDS_WITH_ANIMAL) {
      text = text.replace(word, " ");
    }
    return text;
  }

  /** 상품 ID → 동물 무리 (모르면 null). */
  static Group groupOfProduct(String productId) {
    if (productId == null) {
      return null;
    }
    if (productId.startsWith("K9-")) {
      return Group.DOGS;
    }
    if (productId.startsWith("FL-")) {
      return Group.CATS;
    }
    if (productId.startsWith("AV-")) {
      return Group.BIRDS;
    }
    if (productId.startsWith("FI-")) {
      return Group.FISH;
    }
    if (productId.startsWith("RP-LI-")) {
      return Group.IGUANA;
    }
    if (productId.startsWith("RP-SN-")) {
      return Group.SNAKE;
    }
    return null;
  }

  /** DB 카테고리 → 동물 무리. 파충류는 이구아나와 뱀 둘 다. */
  static List<Group> groupsOfCategory(String categoryId) {
    switch (categoryId) {
      case "DOGS":
        return List.of(Group.DOGS);
      case "CATS":
        return List.of(Group.CATS);
      case "BIRDS":
        return List.of(Group.BIRDS);
      case "FISH":
        return List.of(Group.FISH);
      case "REPTILES":
        return List.of(Group.IGUANA, Group.SNAKE);
      default:
        return List.of();
    }
  }

  /** 먹이 질문(CARE)의 답에 덧붙이는 "주면 안 되는 음식: 초콜릿, 포도·건포도, ..." (없으면 null). */
  static String toxicSummary(Group group) {
    List<String> names = new ArrayList<>();
    for (Food food : FOODS) {
      Verdict verdict = food.verdicts.get(group);
      if (verdict != null && verdict.level == Level.TOXIC) {
        names.add(food.name);
      }
    }
    return names.isEmpty() ? null : "주면 안 되는 음식: " + String.join(", ", names);
  }

  static List<ChatLink> sourcesOf(Group group) {
    return SOURCES.getOrDefault(group, List.of());
  }

  /** 답할 대상 하나: 품목(푸들) 또는 동물 무리(강아지). */
  static final class Target {
    final String name;
    final Group group;
    final String goodFood;
    final List<ChatLink> sources;

    Target(String name, Group group, String goodFood, List<ChatLink> sources) {
      this.name = name;
      this.group = group;
      this.goodFood = goodFood;
      this.sources = sources;
    }

    static Target ofProduct(String productId) {
      Group group = groupOfProduct(productId);
      PetCareGuide.Entry entry = PetCareGuide.of(productId);
      if (group == null || entry == null) {
        return null;
      }
      List<ChatLink> sources = new ArrayList<>(sourcesOf(group));
      sources.addAll(entry.sources);
      return new Target(entry.name, group, entry.food, sources);
    }

    static Target ofGroup(Group group) {
      return new Target(group.label, group, GOOD_FOOD.get(group), sourcesOf(group));
    }
  }

  /**
   * 답변. 대상 동물마다 질문한 음식의 판단과 "이런 사료·먹이가 좋아요"를 보여주고, 해로운 음식을 먹었다면 가까운 동물병원으로 가라고 안내한다.
   */
  static ChatReply answer(String question, List<Target> targets) {
    String normalized = normalize(question);
    List<Food> foods = foodsIn(normalized);
    boolean ate = containsAny(normalized, ATE_WORDS);

    StringBuilder body = new StringBuilder();
    Map<String, ChatLink> links = new LinkedHashMap<>();
    Level worst = null;
    boolean unknownFood = foods.isEmpty();

    for (Target target : targets) {
      if (body.length() > 0) {
        body.append("\n\n");
      }
      body.append('[').append(target.name).append(']');
      boolean judged = false;
      for (Food food : foods) {
        Verdict verdict = food.verdicts.get(target.group);
        if (verdict == null) {
          continue;
        }
        judged = true;
        body.append("\n• ").append(food.name).append(": ").append(verdict.level.label).append(" — ")
            .append(verdict.reason);
        worst = worst == null || verdict.level.compareTo(worst) > 0 ? verdict.level : worst;
      }
      if (!judged) {
        // 이 동물에게는 따로 정리되지 않은 음식이거나 "사람 음식" 전반을 물은 경우
        unknownFood = true;
        body.append("\n• ").append(ChatbotMessages.FOOD_NOT_HUMAN);
      }
      body.append("\n• 이런 사료·먹이가 좋아요: ").append(target.goodFood);
      addLinks(links, target.sources);
    }

    if (targets.isEmpty()) {
      // 어떤 동물인지 모르면 여러 동물에게 공통으로 위험한 음식을 알려주고 동물을 묻는다
      body.append(ChatbotMessages.FOOD_GENERAL).append('\n').append(ChatbotMessages.FOOD_ASK_ANIMAL);
      for (Food food : foods) {
        for (Verdict verdict : food.verdicts.values()) {
          worst = worst == null || verdict.level.compareTo(worst) > 0 ? verdict.level : worst;
        }
      }
      addLinks(links, sourcesOf(Group.DOGS));
    }

    StringBuilder reply = new StringBuilder();
    boolean toHospital = false;
    if (ate && worst == Level.TOXIC) {
      reply.append(ChatbotMessages.FOOD_ATE_TOXIC).append("\n\n");
      toHospital = true;
    } else if (ate && (worst == Level.CAUTION || unknownFood)) {
      reply.append(worst == Level.CAUTION ? ChatbotMessages.FOOD_ATE_CAUTION : ChatbotMessages.FOOD_ATE_HUMAN)
          .append("\n\n");
      toHospital = true;
    }
    reply.append(body);
    if (worst == Level.SAFE && !unknownFood) {
      reply.append("\n\n").append(ChatbotMessages.FOOD_SAFE_NOTE);
    }
    reply.append("\n\n").append(ChatbotMessages.CARE_DISCLAIMER);

    List<ChatLink> linkList = new ArrayList<>();
    if (toHospital) {
      linkList.add(new ChatLink(ChatbotMessages.LINK_FIND_HOSPITAL, ChatbotMessages.FIND_HOSPITAL_URL));
    }
    linkList.addAll(links.values());
    return new ChatReply("ok", reply.toString(), null, null, linkList);
  }

  /** 같은 출처는 한 번만 (주소 기준). */
  private static void addLinks(Map<String, ChatLink> links, List<ChatLink> sources) {
    for (ChatLink link : sources) {
      links.putIfAbsent(link.getUrl(), link);
    }
  }

  private static boolean containsAny(String text, List<String> keywords) {
    for (String keyword : keywords) {
      if (text.contains(keyword)) {
        return true;
      }
    }
    return false;
  }

}
