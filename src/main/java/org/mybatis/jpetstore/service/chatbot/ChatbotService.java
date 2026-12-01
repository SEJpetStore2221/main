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

  public ChatReply answer(String question) {
    if (question == null || question.isBlank()) {
      return new ChatReply("ok", "궁금한 점을 입력해 주세요. 예) 아이와 키우기 좋은 순한 반려동물 추천해줘", null);
    }
    // "푸들 알려줘"처럼 동물 이름이 있으면 API 호출 없이 그 상품을 쓴다
    List<ProductMatch> named = findNamedProducts(question);
    List<ProductMatch> matches = named.isEmpty() ? findRelatedProducts(question) : named;
    if (matches.isEmpty()) {
      // 관련 동물이 없는 질문 (대부분 동물과 관계없는 질문) → 동물 질문을 하도록 안내
      return withExampleQuestions(OFF_TOPIC_REPLY);
    }
    List<String> productIds = new ArrayList<>();
    for (ProductMatch match : matches) {
      productIds.add(match.getProductId());
    }
    List<ChatAction> actions = PetCareGuide.infoActions(productIds);
    // 답변 문장은 Claude 가 검색된 상품 정보만 근거로 쓴다. 쓸 수 없으면 정해진 문구
    String template = named.isEmpty() ? "질문과 관련 있는 상품을 찾았어요." : "말씀하신 동물의 상품이에요.";
    String reply = answerWriter == null ? template
        : answerWriter.write(question, productReference(productIds)).orElse(template);
    // 동물과 관계없는 질문이면 상품 대신 동물 질문을 하도록 안내한다
    if (ClaudeAnswerWriter.isOffTopic(reply)) {
      return withExampleQuestions(OFF_TOPIC_REPLY);
    }
    if (!actions.isEmpty()) {
      reply += "\n키우는 법이나 특징도 알려드릴까요? 아래 버튼을 눌러 주세요.";
    }
    return new ChatReply("ok", reply, matches).withActions(actions);
  }

  static final String OFF_TOPIC_REPLY = "저는 반려동물 상담 챗봇이라 동물과 관련된 질문에만 답할 수 있어요.\n"
      + "키우고 싶은 동물이나 궁금한 반려동물에 대해 물어봐 주세요. 예를 들면 이런 질문이 있어요.";

  /** 아래 버튼을 누르면 바로 물어볼 수 있는 동물 관련 예시 질문. */
  static final List<String> EXAMPLE_QUESTIONS = List.of("아파트에서 키우기 좋은 반려동물 추천해줘", "푸들 키우는 법과 특징 알려줘",
      "페르시안 잘 걸리는 병 알려줘");

  /** 안내 문구 + 예시 질문 버튼 (상품 없음). */
  static ChatReply withExampleQuestions(String reply) {
    List<ChatAction> actions = new ArrayList<>();
    for (String example : EXAMPLE_QUESTIONS) {
      actions.add(new ChatAction(example, example));
    }
    return new ChatReply("ok", reply, null).withActions(actions);
  }

  /** Claude 에게 넘길 [참고 정보]: 찾은 상품의 이름, 분류, 설명, 특징/키우는 법 요약. */
  private String productReference(List<String> productIds) {
    Map<String, Product> products = new LinkedHashMap<>();
    for (Product product : productEmbeddingMapper.getAllProducts()) {
      products.put(product.getProductId(), product);
    }
    StringBuilder reference = new StringBuilder("이 가게에서 질문과 관련 있다고 찾은 상품 (관련도 순):");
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
      PetCareGuide.Entry entry = PetCareGuide.of(productId);
      if (entry != null) {
        reference.append(" / 특징: ").append(entry.traits).append(" / 키우는 법: ").append(entry.care);
      }
    }
    return reference.toString();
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
      return new ChatReply("ok", "어떤 상품의 가격이나 남은 수량이 궁금한지 알려주세요. 예) 푸들 가격 얼마야?", null);
    }
    boolean anyInStock = false;
    for (ItemOffer offer : offers) {
      anyInStock |= offer.isInStock();
    }
    String reply = "관련 상품의 가격과 남은 수량이에요.";
    reply += anyInStock ? "\n이 상품을 장바구니에 담을까요? 원하는 품목의 [장바구니 담기] 버튼을 눌러 주세요." : "\n아쉽게도 지금은 모두 품절이에요.";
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
