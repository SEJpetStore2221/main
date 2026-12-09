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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.mybatis.jpetstore.mapper.QuizMapper;
import org.springframework.stereotype.Service;

/**
 * 동물 종류별 키우는 법 / 먹이 / 특징 / 잘 걸리는 병 질문에 답한다 ({@link PetCareGuide} 의 정보, 출처 링크 포함).
 * <p>
 * git 어떤 동물인지는 질문 속 상품 이름(한국어/영어)으로 찾고, 없으면 "이 아이"처럼 지금 보는 상품을 가리킬 때만 그 상품을 쓴다. 동물을 특정하지 못하면 null 을 돌려주고, 호출하는 쪽이 일반 상품
 * 추천으로 넘긴다 (예: "키우기 쉬운 동물 추천해줘").
 */
@Service
public class PetCareService {

  enum Topic {
    CARE("키우는 법"), FOOD("먹이"), TRAITS("특징"), HEALTH("잘 걸리는 병"), CLIMATE("알맞은 온도·습도");

    final String label;

    Topic(String label) {
      this.label = label;
    }
  }

  private static final Map<Topic, List<String>> TOPIC_KEYWORDS = new LinkedHashMap<>();

  static {
    // 퀴즈에 나오는 돌봄 주제(화장실 개수, 물갈이, 겨울나기, 사회화 등)도 키우는 법 질문으로 본다
    TOPIC_KEYWORDS.put(Topic.CARE,
        List.of("키우", "키울", "키워", "기르", "사육", "돌보", "돌봄", "관리", "환경", "수조", "어항", "케이지", "산책", "운동", "미용", "빗질", "빗어",
            "털", "목욕", "발톱", "부리", "화장실", "모래", "스크래처", "물갈이", "물을갈", "조명", "uvb", "여과", "연못", "새장", "횃대", "사육장", "격리",
            "합사", "겨울", "여름", "더위", "추위", "추워", "더워", "물놀이", "수영", "헤엄", "놀이", "장난감", "사회화", "훈련", "교감", "혼자두", "분리불안",
            "만져", "만지", "안아", "care"));
    TOPIC_KEYWORDS.put(Topic.FOOD,
        List.of("먹이", "사료", "밥", "먹", "식단", "간식", "영양", "급여", "수분", "물을마", "food", "diet", "eat"));
    TOPIC_KEYWORDS.put(Topic.TRAITS,
        List.of("특징", "성격", "습성", "수명", "몇살", "몇년", "오래살", "얼마나살", "크기", "성질", "어떤동물", "어떤애", "원산지", "유래", "고향", "출신",
            "어디서왔", "어느나라", "기원", "몸무게", "무게", "몸길이", "얼마나커", "얼마나크", "다자라", "털색", "색깔", "기억력", "지능", "똑똑", "영리",
            "말을따라", "말을해", "말을잘", "이름이왜", "이름의유래", "원래했던", "원래하던", "하던일", "했던일"));
    // 코골이, 출산처럼 품종의 체질을 묻는 말. 지금 아픈 증상("숨을 못 쉬어")은 의도 분류에서 응급으로 먼저 간다
    TOPIC_KEYWORDS.put(Topic.HEALTH,
        List.of("병", "질환", "유전", "건강", "아프", "걸리", "증상", "코골", "코를골", "코를많이골", "숨소리", "호흡", "출산", "임신", "새끼", "번식",
            "교배", "제왕절개", "난청", "청력", "귀가안들", "결석", "탈구", "관절", "비만", "살찌", "살이찌", "체중", "피부", "눈물", "외이염", "귀청소", "치석",
            "양치", "이빨", "탈피", "허물", "깃털", "헤어볼", "예방접종", "접종", "구충", "백점", "살모넬라", "물리면", "물렸", "독이있", "독사", "독성", "위험",
            "치명", "disease", "health"));
    // 온도·습도(물고기는 수온·염도). "덥석", "추천"과 섞이지 않게 활용형으로 적는다. 겨울·여름 나기는 키우는 법과 함께 보여준다
    TOPIC_KEYWORDS.put(Topic.CLIMATE,
        List.of("온도", "습도", "수온", "염도", "몇도", "더위", "더워", "더운", "덥다", "덥나", "덥지", "덥게", "덥고", "추위", "추워", "추운", "춥다",
            "춥나", "춥지", "춥게", "춥고", "여름", "겨울", "에어컨", "냉방", "난방", "보일러", "히터", "보온", "따뜻하게", "따뜻한곳", "따뜻해야", "시원하게",
            "시원한곳", "시원해야", "가습", "제습", "건조해", "건조한공기", "공기가건조", "실내공기", "열사병", "일사병", "찬바람", "외풍", "temperature",
            "humidity"));
  }

  /** "골든 리트리버 암", "암에 잘 걸려?"의 암. "암컷", "암수"는 아니다. 한 글자라 낱말 앞이 띄어져 있을 때만 본다. */
  private static final Pattern CANCER = Pattern.compile("(^|[^가-힣])암(?![컷수석기호벽])|종양|혈관육종");

  /** "키우기 쉬운 강아지 추천해줘"처럼 종류 중에서 고르는 질문. 이런 질문은 종류 전체 정보를 늘어놓지 않고 상품 추천으로 넘긴다. */
  private static final List<String> CHOOSING_WORDS = List.of("추천", "어떤게", "어떤거", "어떤애가", "어떤동물이", "뭐가좋", "뭐가나", "뭘키우",
      "뭐키우", "고르", "골라", "중에", "중에서", "비교", "쉬운", "초보", "입문", "제일", "가장");
  /** 온도·습도 질문 중 동물을 고르는 말 ("여름에 키우기 좋은 동물", "추운 집에서 키울 수 있는 동물"). */
  private static final List<String> CHOOSING_PHRASES = List.of("키울수있", "키울만한", "키우기좋", "키우기적합", "키우기괜찮", "기를수있",
      "잘맞는동물", "맞는동물", "좋은동물", "적합한동물");

  /** 의도 분류에 쓰는 키워드 (네 주제의 키워드 전부). */
  static final List<String> INTENT_KEYWORDS;

  static {
    List<String> keywords = new ArrayList<>();
    for (List<String> list : TOPIC_KEYWORDS.values()) {
      keywords.addAll(list);
    }
    INTENT_KEYWORDS = List.copyOf(keywords);
  }

  private final ProductEmbeddingMapper productEmbeddingMapper;
  private final ClaudeAnswerWriter answerWriter;
  private final QuizMapper quizMapper;

  public PetCareService(ProductEmbeddingMapper productEmbeddingMapper, ClaudeAnswerWriter answerWriter,
      QuizMapper quizMapper) {
    this.productEmbeddingMapper = productEmbeddingMapper;
    this.answerWriter = answerWriter;
    this.quizMapper = quizMapper;
  }

  /** 동물을 특정하지 못했으면 null. */
  public ChatReply answer(String question, String currentProductId) {
    if (question == null || question.isBlank()) {
      return null;
    }
    Map<String, Product> products = KoreanProductNames.productsById(productEmbeddingMapper.getAllProducts());
    Map<String, String> names = KoreanProductNames.englishNamesOf(products.values());
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(question, names));
    if (productIds.isEmpty() && currentProductId != null && ChatbotService.refersToCurrentProduct(question)) {
      productIds.add(currentProductId);
    }
    // "고양이 평균 수명", "강아지 잘 걸리는 병"처럼 종류만 말했으면 그 종류의 동물 모두 (고르는 질문은 상품 추천으로)
    if (productIds.isEmpty() && asksAboutKind(question)) {
      List<String> categories = KoreanProductNames.findMentionedCategories(question);
      for (Product product : products.values()) {
        if (categories.contains(product.getCategoryId())) {
          productIds.add(product.getProductId());
        }
      }
    }
    // "적정 온도가 몇 도야?"처럼 동물 없이 온도·습도만 물으면 지금 보는 상품으로, 그것도 없으면 어떤 동물인지 묻는다 (동물마다 기준이 달라 추천으로 넘기지 않는다).
    // "추위에 강한 강아지 추천해줘", "여름에 키우기 좋은 동물"처럼 동물을 고르는 질문은 상품 추천으로 넘긴다
    if (productIds.isEmpty() && asksClimate(question) && !asksToChoose(question)) {
      if (PetClimateGuide.of(currentProductId) == null) {
        return ChatReply.ok(ChatbotMessages.CLIMATE_WHICH_ANIMAL).withActions(ChatbotMessages.climateActions());
      }
      productIds.add(currentProductId);
    }

    List<Topic> topics = topicsOf(question);
    StringBuilder reply = new StringBuilder();
    StringBuilder reference = new StringBuilder();
    List<ProductMatch> productLinks = new ArrayList<>();
    List<ChatLink> sources = new ArrayList<>();
    for (String productId : productIds) {
      PetCareGuide.Entry entry = PetCareGuide.of(productId);
      if (entry == null) {
        continue;
      }
      if (reply.length() > 0) {
        reply.append("\n\n");
      }
      reply.append('[').append(entry.name).append(']');
      PetFoodSafety.Group group = PetFoodSafety.groupOfProduct(productId);
      String toxic = group == null ? null : PetFoodSafety.toxicSummary(group);
      for (Topic topic : topics) {
        String text = textOf(productId, entry, topic);
        if (text == null) {
          continue;
        }
        reply.append("\n• ").append(topic.label).append(": ").append(text);
        if (topic == Topic.FOOD && toxic != null) {
          reply.append("\n• ").append(toxic);
        }
      }
      // Claude 에게는 모든 주제를 넘겨 "산책은 몇 번?"처럼 세부 질문에도 답할 수 있게 한다
      reference.append("[").append(entry.name).append("]\n");
      for (Topic topic : Topic.values()) {
        String text = textOf(productId, entry, topic);
        if (text != null) {
          reference.append(topic.label).append(": ").append(text).append('\n');
        }
      }
      if (toxic != null) {
        reference.append(toxic).append('\n');
      }
      String quizFacts = QuizFacts.of(quizMapper, productId);
      if (!quizFacts.isEmpty()) {
        reference.append(QuizFacts.HEADING).append('\n').append(quizFacts);
      }
      if (group != null && topics.contains(Topic.FOOD)) {
        sources.addAll(PetFoodSafety.sourcesOf(group));
      }
      Product product = products.get(productId);
      if (product != null) {
        productLinks.add(ProductMatch.of(product));
      }
      sources.addAll(entry.sources);
      PetClimateGuide.Entry climate = PetClimateGuide.of(productId);
      if (climate != null && topics.contains(Topic.CLIMATE)) {
        sources.addAll(climate.sources);
      }
    }
    if (reply.length() == 0) {
      return null;
    }
    // 여러 동물·주제가 같은 출처를 쓰면 (예: 금붕어 키우는 법과 수온 모두 PetSmart) 링크는 한 번만
    Map<String, ChatLink> uniqueSources = new LinkedHashMap<>();
    for (ChatLink source : sources) {
      uniqueSources.putIfAbsent(source.getUrl(), source);
    }
    sources = new ArrayList<>(uniqueSources.values());
    // 답변 문장은 Claude 가 위 정보만 근거로 질문에 맞게 쓴다. 쓸 수 없으면 정리한 정보를 그대로 보여준다
    String answer = answerWriter == null ? reply.toString()
        : answerWriter.write(asksWhy(question) ? ClaudeAnswerWriter.Task.CARE_REASON : ClaudeAnswerWriter.Task.CARE,
            question, reference.toString()).orElse(reply.toString());
    if (ClaudeAnswerWriter.isOffTopic(answer)) {
      // 동물 이름이 나온 질문이라 보통 일어나지 않지만, Claude 가 관계없다고 보면 정리한 정보를 그대로 보여준다
      answer = reply.toString();
    }
    // 동물을 해치거나 불법인 질문 ("강아지 수면제 먹이면 조용해져?"): 상품 링크, 출처, 안내 문구 없이 답만
    if (ClaudeAnswerWriter.isSafety(answer)) {
      return SupportAnswers.safety(answer);
    }
    return new ChatReply(ChatReply.OK, answer + "\n\n" + ChatbotMessages.CARE_DISCLAIMER, productLinks, null, sources);
  }

  /**
   * 사람 음식 / 위험한 음식 질문 ("강아지 포도 먹여도 돼?", "고양이가 초콜릿 먹었어"). 동물 이름(품목, 종류)으로 대상을 찾고, 없으면 "이 아이"처럼 지금 보는 상품을 가리킬 때만 그 상품을
   * 쓴다. 동물을 모르면 여러 동물에게 공통으로 위험한 음식을 알려주고 어떤 동물인지 묻는다.
   */
  public ChatReply answerFoodSafety(String question, String currentProductId) {
    String animalText = PetFoodSafety.withoutFoodWords(question);
    Map<String, String> names = KoreanProductNames.englishNamesOf(productEmbeddingMapper.getAllProducts());
    List<String> productIds = new ArrayList<>(KoreanProductNames.findMentioned(animalText, names));
    if (productIds.isEmpty() && currentProductId != null && ChatbotService.refersToCurrentProduct(question)) {
      productIds.add(currentProductId);
    }
    List<PetFoodSafety.Target> targets = new ArrayList<>();
    Set<PetFoodSafety.Group> covered = EnumSet.noneOf(PetFoodSafety.Group.class);
    for (String productId : productIds) {
      PetFoodSafety.Target target = PetFoodSafety.Target.ofProduct(productId);
      if (target != null) {
        targets.add(target);
        covered.add(target.group);
      }
    }
    // "강아지 포도 먹여도 돼?"처럼 종류만 말했으면 종류 전체 기준으로 (품목을 말한 종류는 빼고)
    for (String categoryId : KoreanProductNames.findMentionedCategories(animalText)) {
      for (PetFoodSafety.Group group : PetFoodSafety.groupsOfCategory(categoryId)) {
        if (covered.add(group)) {
          targets.add(PetFoodSafety.Target.ofGroup(group));
        }
      }
    }
    return PetFoodSafety.answer(question, targets);
  }

  /** 질문에 나온 주제만. 아무 주제도 없으면 네 가지 모두. */
  static List<Topic> topicsOf(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    List<Topic> topics = new ArrayList<>();
    for (Map.Entry<Topic, List<String>> entry : TOPIC_KEYWORDS.entrySet()) {
      if (containsAny(normalized, entry.getValue()) || entry.getKey() == Topic.HEALTH && mentionsCancer(question)) {
        topics.add(entry.getKey());
      }
    }
    // "왜 키우기 좋아?" → 근거가 되는 특징과 키우는 법
    if (asksWhy(normalized)) {
      for (Topic topic : List.of(Topic.TRAITS, Topic.CARE)) {
        if (!topics.contains(topic)) {
          topics.add(topic);
        }
      }
    }
    // 아무 주제도 없으면 온도·습도를 뺀 네 가지 ("이구아나?" → 키우는 법, 먹이, 특징, 잘 걸리는 병)
    return topics.isEmpty() ? List.of(Topic.CARE, Topic.FOOD, Topic.TRAITS, Topic.HEALTH) : topics;
  }

  /**
   * 종류(강아지, 고양이 등)에 대한 사실을 묻는지: 수명·특징·먹이·건강처럼 주제가 분명하고, 그 종류 중에서 고르는 질문이 아닐 때. "강아지 키우는 법"처럼 돌봄만 물으면 종류 전체가 아니라 상품 추천
   * 쪽에서 가까운 동물로 답한다.
   */
  static boolean asksAboutKind(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    if (containsAny(normalized, CHOOSING_WORDS) || ChatbotService.wantsToBuy(question)) {
      return false;
    }
    if (mentionsCancer(question)) {
      return true;
    }
    for (Topic topic : List.of(Topic.TRAITS, Topic.HEALTH, Topic.FOOD)) {
      if (containsAny(normalized, TOPIC_KEYWORDS.get(topic))) {
        return true;
      }
    }
    // 온도·습도만 물을 때는 "여름에 키우기 좋은 강아지"처럼 고르는 말이 없을 때만
    return asksClimate(question) && !asksToChoose(question);
  }

  /** 질문에 병으로서의 "암"이 나오는지 (띄어쓰기를 지우기 전의 질문). */
  static boolean mentionsCancer(String question) {
    return question != null && CANCER.matcher(question.toLowerCase(Locale.ROOT)).find();
  }

  /** 종류 중에서 고르거나 살 동물을 찾는 질문인지 ("키우기 쉬운 강아지 추천해줘", "시원한 곳에서 키울 수 있는 동물"). */
  private static boolean asksToChoose(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    return containsAny(normalized, CHOOSING_WORDS) || containsAny(normalized, CHOOSING_PHRASES)
        || ChatbotService.wantsToBuy(question);
  }

  /** 온도·습도(수온·염도, 더위·추위 포함)를 묻는지. */
  static boolean asksClimate(String question) {
    return question != null
        && containsAny(question.toLowerCase(Locale.ROOT).replaceAll("\\s+", ""), TOPIC_KEYWORDS.get(Topic.CLIMATE));
  }

  static boolean asksWhy(String question) {
    String normalized = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    return containsAny(normalized, ChatIntentClassifier.REASON_WORDS);
  }

  /** 주제의 정보 (온도·습도 정보가 없는 동물은 null). */
  private static String textOf(String productId, PetCareGuide.Entry entry, Topic topic) {
    return switch (topic) {
      case CLIMATE -> {
        PetClimateGuide.Entry climate = PetClimateGuide.of(productId);
        yield climate == null ? null : climate.text;
      }
      case CARE -> entry.care;
      case FOOD -> entry.food;
      case TRAITS -> entry.traits;
      case HEALTH -> entry.health;
    };
  }

}
