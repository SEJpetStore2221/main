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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.mapper.ItemMapper;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.springframework.stereotype.Service;

/**
 * 상품 상담 챗봇: 질문을 임베딩해 pgvector 에서 가까운 상품을 찾아 추천한다 (RAG 의 검색 단계).
 * <p>
 * TODO 답변 문장 생성 LLM 을 붙이면 {@link #answer} 에서 검색된 상품을 프롬프트 컨텍스트로 넘기면 된다.
 */
@Service
public class ChatbotService {

  /** 추천 상품 최대 개수. */
  static final int TOP_K = 3;

  /** 이보다 유사도가 낮으면 관련 없는 상품으로 본다. 실제 질문으로 확인하며 조정. */
  static final double MIN_SIMILARITY = 0.3;

  private final EmbeddingClient embeddingClient;
  private final ProductEmbeddingMapper productEmbeddingMapper;
  private final ItemMapper itemMapper;
  private final ClaudeAnswerWriter answerWriter;

  public ChatbotService(EmbeddingClient embeddingClient, ProductEmbeddingMapper productEmbeddingMapper,
      ItemMapper itemMapper, ClaudeAnswerWriter answerWriter) {
    this.embeddingClient = embeddingClient;
    this.productEmbeddingMapper = productEmbeddingMapper;
    this.itemMapper = itemMapper;
    this.answerWriter = answerWriter;
  }

  /** "사고 싶어", "입양하고 싶어"처럼 살 마음이 있는 질문 → 정보 버튼 대신 가격·재고 버튼을 보여준다. */
  static final List<String> BUY_WORDS = List.of("사고싶", "살래", "사려고", "사려면", "사면", "살까", "구매", "입양", "분양", "데려오", "데려올");

  public ChatReply answer(String question) {
    return answer(question, null);
  }

  /**
   * @param currentProductId
   *          사용자가 보고 있는 상품 페이지 (없으면 null). "이거 살까 말까 고민돼"처럼 가리키는 말이 있고 다른 동물 이름이 없으면 이 상품으로 답한다.
   */
  public ChatReply answer(String question, String currentProductId) {
    if (question == null || question.isBlank()) {
      return new ChatReply("ok", ChatbotMessages.EMPTY_QUESTION, null);
    }
    // 1) "푸들 알려줘"처럼 동물 이름이 있으면 그 상품 (API 호출 없음). 없고 "이거", "얘"면 보고 있는 상품
    List<ProductMatch> named = findNamedProducts(question);
    boolean current = false;
    if (named.isEmpty() && currentProductId != null && refersToCurrentProduct(question)) {
      named = productMatches(List.of(currentProductId));
      current = !named.isEmpty();
    }
    // 2) "새 사고 싶어"처럼 동물 종류만 있으면 그 종류의 상품 (한 글자 "새"는 임베딩 검색이 못 찾는다)
    List<String> categories = named.isEmpty() ? KoreanProductNames.findMentionedCategories(question) : List.of();
    List<ProductMatch> byCategory = categories.isEmpty() ? List.of() : findCategoryProducts(question, categories);
    // 3) 그 밖에는 임베딩 검색
    List<ProductMatch> matches = !named.isEmpty() ? named
        : !byCategory.isEmpty() ? byCategory : findRelatedProducts(question);
    // 4) 검색에도 안 걸리면("혼자 사는 직장인인데 키우기 쉬운 거", "햄스터 있어요?") 상품 전체를 Claude 에게 넘겨 동물 질문인지부터 판단하게 한다
    boolean allProducts = matches.isEmpty();
    if (allProducts) {
      if (answerWriter == null || !answerWriter.isAvailable()) {
        return withExampleQuestions(ChatbotMessages.OFF_TOPIC);
      }
      matches = productMatches(null);
    }
    // 답변 문장은 Claude 가 찾은 상품 정보만 근거로 쓴다. 쓸 수 없으면 정해진 문구
    String template = allProducts ? ChatbotMessages.OFF_TOPIC
        : !named.isEmpty() ? ChatbotMessages.NAMED_PRODUCTS : !byCategory.isEmpty()
            ? ChatbotMessages.categoryProducts(categoryLabels(categories)) : ChatbotMessages.PRODUCTS_FOUND;
    String reply = answerWriter == null ? template : answerWriter
        .write(ClaudeAnswerWriter.Task.PRODUCT, question, productReference(idsOf(matches), current)).orElse(template);
    // 동물과 관계없는 질문이면 상품 대신 동물 질문을 하도록 안내한다
    if (ClaudeAnswerWriter.isOffTopic(reply) || reply.equals(ChatbotMessages.OFF_TOPIC)) {
      return withExampleQuestions(ChatbotMessages.OFF_TOPIC);
    }
    // 동물을 해치거나 불법인 질문: 상품 링크나 "키우는 법도 알려드릴까요?" 버튼을 붙이지 않는다
    if (ClaudeAnswerWriter.isSafety(reply)) {
      return SupportAnswers.safety(reply);
    }
    // 검색에 함께 걸렸지만 답변에서 소개하지 않은 상품은 링크/버튼에서 뺀다 (예: "물에 사는 동물"에 섞인 푸들)
    if (named.isEmpty() && !reply.equals(template)) {
      List<ProductMatch> mentioned = mentionedIn(reply, matches);
      // 상품 전체를 넘긴 경우와 "준비된 정보가 없어요"로 답한 경우에는 소개한 상품이 없으면 링크도 붙이지 않는다
      if (!mentioned.isEmpty() || allProducts || reply.contains(ClaudeAnswerWriter.NO_INFO)) {
        matches = mentioned.size() > TOP_K ? mentioned.subList(0, TOP_K) : mentioned;
      }
    } else if (reply.startsWith(ClaudeAnswerWriter.NO_INFO) && mentionedIn(reply, matches).isEmpty()) {
      // "푸들 2마리 이름 추천해줘"처럼 답할 정보가 없으면 정보 버튼을 붙이지 않는다 (상품 링크만)
      return new ChatReply("ok", reply, matches);
    }
    if (matches.isEmpty()) {
      return new ChatReply("ok", reply, null);
    }
    boolean wantsToBuy = wantsToBuy(question);
    List<ChatAction> actions = wantsToBuy ? priceActions(matches) : PetCareGuide.infoActions(idsOf(matches));
    if (!actions.isEmpty()) {
      reply += "\n" + (wantsToBuy ? ChatbotMessages.ASK_PRICE : ChatbotMessages.ASK_INFO);
    }
    return new ChatReply("ok", reply, matches).withActions(actions);
  }

  /** 살 마음이 있는 질문인지. "몇 살까지 살아?"의 "살까"는 나이를 묻는 말이라 빼고 본다. */
  static boolean wantsToBuy(String question) {
    String normalized = question.replaceAll("\\s+", "").replace("몇살", "").replace("살까지", "");
    return containsAny(normalized, BUY_WORDS);
  }

  /** 상품 ID 들의 검색 결과 형식 (null 이면 상품 전체). DB 에 없는 ID 는 뺀다. */
  private List<ProductMatch> productMatches(List<String> productIds) {
    List<ProductMatch> matches = new ArrayList<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      if (productIds == null || productIds.contains(product.getProductId())) {
        ProductMatch match = new ProductMatch();
        match.setProductId(product.getProductId());
        match.setCategoryId(product.getCategoryId());
        match.setName(product.getName());
        match.setSimilarity(1.0);
        matches.add(match);
      }
    }
    return matches;
  }

  /** 상품마다 [OO 가격·재고 보기] 버튼 (최대 3개). 누르면 가격/남은 수량과 [장바구니 담기] 버튼이 나온다. */
  private static List<ChatAction> priceActions(List<ProductMatch> matches) {
    List<ChatAction> actions = new ArrayList<>();
    for (ProductMatch match : matches) {
      if (actions.size() == 3) {
        break;
      }
      PetCareGuide.Entry entry = PetCareGuide.of(match.getProductId());
      List<String> koreanNames = KoreanProductNames.namesListOf(match.getProductId());
      String name = entry != null ? entry.name : !koreanNames.isEmpty() ? koreanNames.get(0) : match.getName();
      actions.add(new ChatAction(ChatbotMessages.priceButtonLabel(name), ChatbotMessages.priceButtonQuestion(name)));
    }
    return actions;
  }

  /** 질문에 나온 동물 종류의 상품. 많으면(강아지 6종) 임베딩 검색으로 그중 질문에 가까운 것만, 검색이 안 되면 앞에서부터 {@link #TOP_K}개. */
  private List<ProductMatch> findCategoryProducts(String question, List<String> categories) {
    List<ProductMatch> inCategory = new ArrayList<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      if (categories.contains(product.getCategoryId())) {
        ProductMatch match = new ProductMatch();
        match.setProductId(product.getProductId());
        match.setCategoryId(product.getCategoryId());
        match.setName(product.getName());
        match.setSimilarity(1.0);
        inCategory.add(match);
      }
    }
    if (inCategory.size() <= TOP_K) {
      return inCategory;
    }
    try {
      List<ProductMatch> ranked = new ArrayList<>();
      for (ProductMatch match : findRelatedProducts(question)) {
        if (categories.contains(match.getCategoryId())) {
          ranked.add(match);
        }
      }
      if (!ranked.isEmpty()) {
        return ranked;
      }
    } catch (ChatbotUnavailableException e) {
      // 검색을 못 써도 종류별 상품은 보여줄 수 있다
    }
    return inCategory.subList(0, TOP_K);
  }

  private static String categoryLabels(List<String> categories) {
    List<String> labels = new ArrayList<>();
    for (String category : categories) {
      labels.add(KoreanProductNames.CATEGORY_LABELS.getOrDefault(category, category));
    }
    return String.join("·", labels);
  }

  private static List<String> idsOf(List<ProductMatch> matches) {
    List<String> ids = new ArrayList<>();
    for (ProductMatch match : matches) {
      ids.add(match.getProductId());
    }
    return ids;
  }

  private static boolean containsAny(String question, List<String> words) {
    String normalized = question.replaceAll("\\s+", "");
    for (String word : words) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  /** 답변 문장에 이름(영어/한국어, 공백 무시)이 나온 상품만. */
  static List<ProductMatch> mentionedIn(String reply, List<ProductMatch> matches) {
    String text = reply.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "");
    List<ProductMatch> mentioned = new ArrayList<>();
    for (ProductMatch match : matches) {
      List<String> names = new ArrayList<>(KoreanProductNames.namesListOf(match.getProductId()));
      if (match.getName() != null) {
        names.add(match.getName());
      }
      for (String name : names) {
        if (text.contains(name.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", ""))) {
          mentioned.add(match);
          break;
        }
      }
    }
    return mentioned;
  }

  /** 안내 문구 + 예시 질문 버튼 (상품 없음). */
  static ChatReply withExampleQuestions(String reply) {
    List<ChatAction> actions = new ArrayList<>();
    for (String example : ChatbotMessages.EXAMPLE_QUESTIONS) {
      actions.add(new ChatAction(example, example));
    }
    return new ChatReply("ok", reply, null).withActions(actions);
  }

  /** Claude 에게 넘길 [참고 정보]: 찾은 상품의 이름, 분류, 설명, 특징/키우는 법 요약. */
  private String productReference(List<String> productIds, boolean current) {
    Map<String, Product> products = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
    }
    StringBuilder reference = new StringBuilder(
        current ? "질문의 '이거', '얘'가 가리키는 상품 (답에서는 '이 불독'처럼 상품 이름으로 부른다):" : "이 가게에서 질문과 관련 있다고 찾은 상품 (관련도 순):");
    for (String productId : productIds) {
      Product product = products.get(productId);
      if (product == null) {
        continue;
      }
      reference.append("\n- ").append(product.getName());
      String koreanNames = KoreanProductNames.namesOf(productId);
      if (!koreanNames.isEmpty()) {
        reference.append(" (").append(koreanNames).append(')');
      }
      reference.append(" / 분류: ").append(product.getCategoryId());
      String description = product.getDescription() == null ? ""
          : product.getDescription().replaceAll("<[^>]*>", "").trim();
      if (!description.isEmpty()) {
        reference.append(" / 상품 설명: ").append(description);
      }
      String priceRange = priceRange(productId);
      if (priceRange != null) {
        reference.append(" / 가격대: ").append(priceRange);
      }
      PetCareGuide.Entry entry = PetCareGuide.of(productId);
      if (entry != null) {
        reference.append(" / 특징: ").append(entry.traits).append(" / 키우는 법: ").append(entry.care);
      }
    }
    return reference.toString();
  }

  /** 품목들의 가격대 ("$18.50" 또는 "$18.50 ~ $22.00"). 품목이 없으면 null. */
  private String priceRange(String productId) {
    if (itemMapper == null) {
      return null;
    }
    java.math.BigDecimal min = null;
    java.math.BigDecimal max = null;
    for (Item item : itemMapper.getItemListByProduct(productId)) {
      java.math.BigDecimal price = item.getListPrice();
      if (price == null) {
        continue;
      }
      min = min == null || price.compareTo(min) < 0 ? price : min;
      max = max == null || price.compareTo(max) > 0 ? price : max;
    }
    if (min == null) {
      return null;
    }
    return min.compareTo(max) == 0 ? ChatbotMessages.price(min)
        : ChatbotMessages.price(min) + " ~ " + ChatbotMessages.price(max);
  }

  /** 질문에 이름이 나온 상품 (한국어/영어, API 호출 없음). */
  private List<ProductMatch> findNamedProducts(String question) {
    Map<String, Product> products = new LinkedHashMap<>();
    Map<String, String> names = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
      names.put(product.getProductId(), product.getName());
    }
    List<ProductMatch> matches = new ArrayList<>();
    for (String productId : KoreanProductNames.findMentioned(question, names)) {
      Product product = products.get(productId);
      ProductMatch match = new ProductMatch();
      match.setProductId(productId);
      match.setCategoryId(product.getCategoryId());
      match.setName(product.getName());
      match.setSimilarity(1.0);
      matches.add(match);
    }
    return matches;
  }

  /**
   * 가격/남은 수량 질문: 관련 상품의 품목별 이름, 가격, 남은 수량을 알려주고 장바구니에 담을지 묻는다.
   *
   * @param currentProductId
   *          사용자가 보고 있는 상품 페이지 (없으면 null). "이거 얼마야?"처럼 가리키는 말이면 이 상품을 쓴다.
   */
  public ChatReply answerPriceAndStock(String question, String currentProductId) {
    boolean hasCurrent = currentProductId != null && !currentProductId.isBlank();
    boolean blank = question == null || question.isBlank();
    List<String> productIds = new ArrayList<>();
    if (hasCurrent && (blank || refersToCurrentProduct(question))) {
      productIds.add(currentProductId);
    } else if (!blank) {
      // 상품 이름(한국어/영어)이 들어 있으면 API 호출 없이 그 상품을 쓴다
      Map<String, String> names = new LinkedHashMap<>();
      for (Product product : productEmbeddingMapper.getAllProducts()) {
        names.put(product.getProductId(), product.getName());
      }
      productIds.addAll(KoreanProductNames.findMentioned(question, names));
      if (productIds.isEmpty()) {
        for (ProductMatch match : findRelatedProducts(question)) {
          productIds.add(match.getProductId());
        }
      }
      if (productIds.isEmpty() && hasCurrent) {
        productIds.add(currentProductId);
      }
    }

    List<ItemOffer> offers = new ArrayList<>();
    for (String productId : productIds) {
      for (Item item : itemMapper.getItemListByProduct(productId)) {
        offers.add(ItemOffer.of(item, itemMapper.getInventoryQuantity(item.getItemId())));
      }
    }
    if (offers.isEmpty()) {
      return new ChatReply("ok", ChatbotMessages.ASK_WHICH_PRICE, null);
    }
    boolean anyInStock = false;
    for (ItemOffer offer : offers) {
      anyInStock |= offer.isInStock();
    }
    String reply = ChatbotMessages.PRICE_INTRO + "\n"
        + (anyInStock ? ChatbotMessages.PRICE_ASK_ADD : ChatbotMessages.PRICE_SOLD_OUT);
    return new ChatReply("ok", reply, null, offers);
  }

  /** "이거", "이 상품"처럼 지금 보고 있는 상품을 가리키는지 (공백 무시). */
  static boolean refersToCurrentProduct(String question) {
    if (question == null) {
      return false;
    }
    String normalized = question.replaceAll("\\s+", "");
    for (String word : CURRENT_PRODUCT_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  private static final List<String> CURRENT_PRODUCT_WORDS = List.of("이거", "이것", "이건", "이상품", "이제품", "이아이", "얘", "이동물",
      "이녀석", "여기");

  /** 질문을 임베딩해 유사도가 기준 이상인 상품을 최대 {@link #TOP_K}개 찾는다. */
  private List<ProductMatch> findRelatedProducts(String question) {
    ensureProductsIndexed();
    float[] queryVector = embeddingClient.embed(List.of(question.trim()), EmbeddingClient.InputType.QUERY).get(0);
    List<ProductMatch> matches = new ArrayList<>();
    for (ProductMatch match : productEmbeddingMapper.findNearestProducts(toVectorLiteral(queryVector), TOP_K)) {
      if (match.getSimilarity() >= MIN_SIMILARITY) {
        matches.add(match);
      }
    }
    return matches;
  }

  /** 임베딩이 없거나 원문(상품 정보/한국어 이름)이 바뀐 상품만 다시 색인한다. 상품은 16개뿐이라 API 한 번으로 끝난다. */
  synchronized void ensureProductsIndexed() {
    List<Product> products = productEmbeddingMapper.getAllProducts();
    Map<String, String> stored = new HashMap<>();
    for (Map<String, String> row : productEmbeddingMapper.getEmbeddedContents()) {
      stored.put(row.get("productId"), row.get("content"));
    }
    List<Product> changed = new ArrayList<>();
    List<String> contents = new ArrayList<>();
    for (Product product : products) {
      String content = toDocument(product);
      if (!content.equals(stored.get(product.getProductId()))) {
        changed.add(product);
        contents.add(content);
      }
    }
    if (changed.isEmpty()) {
      return;
    }
    List<float[]> vectors = embeddingClient.embed(contents, EmbeddingClient.InputType.DOCUMENT);
    for (int i = 0; i < changed.size(); i++) {
      productEmbeddingMapper.upsertEmbedding(changed.get(i).getProductId(), contents.get(i),
          embeddingClient.modelName(), toVectorLiteral(vectors.get(i)));
    }
  }

  /** 상품 설명에는 &lt;image&gt; 태그가 섞여 있으므로 제거한 뒤 임베딩한다. */
  static String toDocument(Product product) {
    String description = product.getDescription() == null ? ""
        : product.getDescription().replaceAll("<[^>]*>", "").trim();
    String koreanNames = KoreanProductNames.namesOf(product.getProductId());
    return "Category: " + product.getCategoryId() + ". Name: " + product.getName()
        + (koreanNames.isEmpty() ? "" : ". Korean name: " + koreanNames) + ". Description: " + description;
  }

  /** pgvector 입력 형식 "[0.1,0.2,...]". */
  static String toVectorLiteral(float[] vector) {
    StringBuilder sb = new StringBuilder(vector.length * 10).append('[');
    for (int i = 0; i < vector.length; i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(vector[i]);
    }
    return sb.append(']').toString();
  }

}
