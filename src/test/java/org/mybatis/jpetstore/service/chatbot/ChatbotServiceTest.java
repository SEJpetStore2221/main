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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.mapper.ItemMapper;
import org.mybatis.jpetstore.mapper.ProductEmbeddingMapper;
import org.mybatis.jpetstore.mapper.QuizMapper;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

  @Mock
  private EmbeddingClient embeddingClient;

  @Mock
  private ProductEmbeddingMapper mapper;

  @Mock
  private ItemMapper itemMapper;

  @Mock
  private ClaudeAnswerWriter answerWriter;

  @Mock
  private QuizMapper quizMapper;

  @InjectMocks
  private ChatbotService service;

  private static Product product(String id, String category, String name, String description) {
    Product product = new Product();
    product.setProductId(id);
    product.setCategoryId(category);
    product.setName(name);
    product.setDescription(description);
    return product;
  }

  private static ProductMatch match(String id, double similarity) {
    ProductMatch match = new ProductMatch();
    match.setProductId(id);
    match.setSimilarity(similarity);
    return match;
  }

  @Test
  void blankQuestionDoesNotCallApi() {
    ChatReply reply = service.answer("  ");

    assertThat(reply.getStatus()).isEqualTo("ok");
    verify(embeddingClient, never()).embed(any(), any());
  }

  @Test
  void indexesProductsOnFirstQuestionAndFiltersLowSimilarity() {
    Product bulldog = product("K9-BD-01", "DOGS", "Bulldog", "<image src=\"x.gif\">Friendly dog from England");
    when(mapper.getAllProducts()).thenReturn(List.of(bulldog));
    when(mapper.getEmbeddedContents()).thenReturn(List.of());
    when(embeddingClient.modelName()).thenReturn("voyage-4-lite");
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.DOCUMENT)))
        .thenReturn(List.of(new float[] { 0.5f, 0.25f }));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f, 0f }));
    when(mapper.findNearestProducts(eq("[1.0,0.0]"), anyInt()))
        .thenReturn(List.of(match("K9-BD-01", 0.8), match("FI-SW-01", 0.1)));

    ChatReply reply = service.answer("순한 반려동물 추천해줘");

    verify(mapper).upsertEmbedding("K9-BD-01",
        "Category: DOGS. Name: Bulldog. Korean name: 불독, 불도그. Description: Friendly dog from England", "voyage-4-lite",
        "[0.5,0.25]");
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("K9-BD-01");
  }

  @Test
  void namedAnimalGivesProductLinkAndInfoButtonWithoutApi() {
    when(mapper.getAllProducts()).thenReturn(
        List.of(product("K9-PO-02", "DOGS", "Poodle", "dog"), product("K9-BD-01", "DOGS", "Bulldog", "dog")));

    ChatReply reply = service.answer("푸들에 대해 알려줘");

    verify(embeddingClient, never()).embed(any(), any());
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("K9-PO-02");
    assertThat(reply.getReply()).contains("키우는 법이나 특징도 알려드릴까요?");
    assertThat(reply.getActions()).extracting(ChatAction::getMessage).containsExactly("푸들 키우는 법과 특징 알려줘");
  }

  @Test
  void referenceHasFoodHealthAndQuizFacts() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-BD-01", "DOGS", "Bulldog", "dog")));
    Quiz quiz = new Quiz();
    quiz.setQuestion("불독의 원산지는?");
    quiz.setChoice1("영국");
    quiz.setChoice2("멕시코");
    quiz.setChoice3("일본");
    quiz.setChoice4("이집트");
    quiz.setAnswer(1);
    quiz.setExplanation("불독은 영국에서 유래했습니다.");
    when(quizMapper.getQuizListByProduct("K9-BD-01")).thenReturn(List.of(quiz));
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("불독 알려줘"),
        argThat(reference -> reference.contains(" / 먹이: ") && reference.contains("단두종 기도 증후군")
            && reference.contains("불독의 원산지는? → 영국 (불독은 영국에서 유래했습니다.)") && !reference.contains("멕시코"))))
                .thenReturn(java.util.Optional.of("불독은 영국에서 유래한 순한 개예요."));

    assertThat(service.answer("불독 알려줘").getReply()).startsWith("불독은 영국에서 유래한 순한 개예요.");
  }

  @Test
  void offTopicQuestionIsRedirectedToAnimalQuestions() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-PO-02", "DOGS", "Poodle", "dog")));
    when(mapper.getEmbeddedContents()).thenReturn(List.of(Map.of("productId", "K9-PO-02", "content",
        ChatbotService.toDocument(product("K9-PO-02", "DOGS", "Poodle", "dog")))));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f }));
    when(mapper.findNearestProducts(anyString(), anyInt())).thenReturn(List.of(match("K9-PO-02", 0.35)));
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("오늘 날씨 어때?"), anyString()))
        .thenReturn(java.util.Optional.of("OFF_TOPIC"));

    ChatReply reply = service.answer("오늘 날씨 어때?");

    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.OFF_TOPIC);
    assertThat(reply.getProducts()).isEmpty();
    assertThat(reply.getActions()).extracting(ChatAction::getMessage)
        .containsExactlyElementsOf(ChatbotMessages.EXAMPLE_QUESTIONS);
  }

  @Test
  void birdPurchaseQuestionShowsBirdProductsWithPriceButtons() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("AV-CB-01", "BIRDS", "Amazon Parrot", "bird"),
        product("AV-SB-02", "BIRDS", "Finch", "bird"), product("K9-PO-02", "DOGS", "Poodle", "dog")));

    ChatReply reply = service.answer("새 사고 싶어");

    // 한 글자 "새"는 임베딩 검색 없이 동물 종류로 찾는다
    verify(embeddingClient, never()).embed(any(), any());
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("AV-CB-01", "AV-SB-02");
    assertThat(reply.getReply()).startsWith("이 가게의 새 상품이에요.").contains(ChatbotMessages.ASK_PRICE);
    assertThat(reply.getActions()).extracting(ChatAction::getMessage).containsExactly("아마존 앵무새 가격 얼마야?", "핀치 가격 얼마야?");
  }

  @Test
  void categoryWordsNeedToStandAlone() {
    assertThat(KoreanProductNames.findMentionedCategories("새 사고 싶어")).containsExactly("BIRDS");
    assertThat(KoreanProductNames.findMentionedCategories("새를 키우고 싶어요")).containsExactly("BIRDS");
    assertThat(KoreanProductNames.findMentionedCategories("개 입양하고 싶어")).containsExactly("DOGS");
    assertThat(KoreanProductNames.findMentionedCategories("고양이랑 강아지 중에")).containsExactly("DOGS", "CATS");
    // 다른 낱말 속 "새", "개", "뱀"은 동물 종류가 아니다
    assertThat(KoreanProductNames.findMentionedCategories("새로운 동물 추천해줘")).isEmpty();
    assertThat(KoreanProductNames.findMentionedCategories("냄새 안 나는 동물")).isEmpty();
    assertThat(KoreanProductNames.findMentionedCategories("3개 사고 싶어")).isEmpty();
    assertThat(KoreanProductNames.findMentionedCategories("방울뱀 가격")).isEmpty();
  }

  @Test
  void linksKeepOnlyProductsTheAnswerTalksAbout() {
    ProductMatch goldfish = match("FI-FW-02", 0.6);
    goldfish.setName("Goldfish");
    ProductMatch poodle = match("K9-PO-02", 0.31);
    poodle.setName("Poodle");
    assertThat(ChatbotService.mentionedIn("물에 사는 동물로는 금붕어가 있어요.", List.of(goldfish, poodle)))
        .extracting(ProductMatch::getProductId).containsExactly("FI-FW-02");
    assertThat(ChatbotService.mentionedIn("Goldfish 를 추천해요", List.of(goldfish, poodle))).hasSize(1);
  }

  @Test
  void claudeWritesProductAnswerFromFoundProducts() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-PO-02", "DOGS", "Poodle", "Cute dog from France")));
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("푸들 어때?"),
        org.mockito.ArgumentMatchers.contains("Cute dog from France")))
            .thenReturn(java.util.Optional.of("푸들은 영리하고 털이 잘 안 빠져요."));

    ChatReply reply = service.answer("푸들 어때?");

    assertThat(reply.getReply()).startsWith("푸들은 영리하고 털이 잘 안 빠져요.").contains("키우는 법이나 특징도 알려드릴까요?");
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("K9-PO-02");
  }

  @Test
  void skipsIndexingWhenAlreadyIndexed() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-BD-01", "DOGS", "Bulldog", "dog")));
    when(mapper.getEmbeddedContents()).thenReturn(List.of(Map.of("productId", "K9-BD-01", "content",
        "Category: DOGS. Name: Bulldog. Korean name: 불독, 불도그. Description: dog")));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f }));

    ChatReply reply = service.answer("고양이");

    verify(mapper, never()).upsertEmbedding(anyString(), anyString(), anyString(), anyString());
    assertThat(reply.getProducts()).isEmpty();
  }

  @Test
  void parsesVoyageResponseInIndexOrder() throws Exception {
    String json = "{\"data\":[{\"embedding\":[0.3,0.4],\"index\":1},{\"embedding\":[0.1,0.2],\"index\":0}]}";

    List<float[]> vectors = VoyageEmbeddingClient.parseEmbeddings(new ObjectMapper().readTree(json), 2);

    assertThat(vectors.get(0)).containsExactly(0.1f, 0.2f);
    assertThat(vectors.get(1)).containsExactly(0.3f, 0.4f);
  }

  @Test
  void voyageClientUnavailableWithoutKey() {
    assertThat(new VoyageEmbeddingClient("", "voyage-4-lite").isAvailable()).isFalse();
  }

  private static Item item(String itemId, String productId, String name, String attribute, String price) {
    Product product = product(productId, "DOGS", name, "dog");
    Item item = new Item();
    item.setItemId(itemId);
    item.setProduct(product);
    item.setAttribute1(attribute);
    item.setListPrice(new BigDecimal(price));
    return item;
  }

  @Test
  void priceQuestionOnProductPageUsesCurrentProductWithoutApi() {
    when(itemMapper.getItemListByProduct("K9-BD-01"))
        .thenReturn(List.of(item("EST-6", "K9-BD-01", "Bulldog", "Male Adult", "18.50"),
            item("EST-7", "K9-BD-01", "Bulldog", "Female Puppy", "18.50")));
    when(itemMapper.getInventoryQuantity("EST-6")).thenReturn(10);
    when(itemMapper.getInventoryQuantity("EST-7")).thenReturn(0);

    ChatReply reply = service.answerPriceAndStock("이거 얼마야?", "K9-BD-01");

    verify(embeddingClient, never()).embed(any(), any());
    assertThat(reply.getItems()).extracting(ItemOffer::getItemId).containsExactly("EST-6", "EST-7");
    assertThat(reply.getItems().get(0).getProductName()).isEqualTo("Bulldog");
    assertThat(reply.getItems().get(0).getDescription()).isEqualTo("Male Adult");
    assertThat(reply.getItems().get(1).isInStock()).isFalse();
    assertThat(reply.getReply()).contains("장바구니에 담을까요?");
  }

  @Test
  void priceQuestionMatchesKoreanProductNameWithoutApi() {
    when(mapper.getAllProducts()).thenReturn(
        List.of(product("K9-PO-02", "DOGS", "Poodle", "dog"), product("K9-BD-01", "DOGS", "Bulldog", "dog")));
    when(itemMapper.getItemListByProduct("K9-PO-02"))
        .thenReturn(List.of(item("EST-8", "K9-PO-02", "Poodle", "Male Puppy", "18.50")));
    when(itemMapper.getInventoryQuantity("EST-8")).thenReturn(0);

    ChatReply reply = service.answerPriceAndStock("푸들 남은 수량 알려줘", null);

    verify(embeddingClient, never()).embed(any(), any());
    assertThat(reply.getItems()).extracting(ItemOffer::getItemId).containsExactly("EST-8");
    assertThat(reply.getReply()).contains("품절");
  }

  @Test
  void priceQuestionFallsBackToVectorSearch() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-PO-02", "DOGS", "Poodle", "dog")));
    when(mapper.getEmbeddedContents()).thenReturn(List.of(
        Map.of("productId", "K9-PO-02", "content", "Category: DOGS. Name: Poodle. Korean name: 푸들. Description: dog")));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f }));
    when(mapper.findNearestProducts(anyString(), anyInt())).thenReturn(List.of(match("K9-PO-02", 0.7)));
    when(itemMapper.getItemListByProduct("K9-PO-02"))
        .thenReturn(List.of(item("EST-8", "K9-PO-02", "Poodle", "Male Puppy", "18.50")));
    when(itemMapper.getInventoryQuantity("EST-8")).thenReturn(3);

    ChatReply reply = service.answerPriceAndStock("곱슬곱슬한 강아지 가격", null);

    assertThat(reply.getItems()).extracting(ItemOffer::getQuantity).containsExactly(3);
    assertThat(reply.getReply()).contains("장바구니에 담을까요?");
  }

  @Test
  void findsMentionedProductsInKoreanAndEnglish() {
    Map<String, String> names = Map.of("K9-RT-01", "Golden Retriever", "K9-RT-02", "Labrador Retriever", "K9-PO-02",
        "Poodle");
    assertThat(KoreanProductNames.findMentioned("리트리버 얼마야", names)).containsExactlyInAnyOrder("K9-RT-01", "K9-RT-02");
    assertThat(KoreanProductNames.findMentioned("poodle price", names)).containsExactly("K9-PO-02");
    assertThat(KoreanProductNames.findMentioned("고양이 가격", names)).isEmpty();
  }

  @Test
  void unmatchedQuestionLetsClaudeChooseFromAllProducts() {
    Product bulldog = product("K9-BD-01", "DOGS", "Bulldog", "dog");
    Product goldfish = product("FI-FW-02", "FISH", "Goldfish", "fish");
    when(mapper.getAllProducts()).thenReturn(List.of(bulldog, goldfish));
    when(mapper.getEmbeddedContents())
        .thenReturn(List.of(Map.of("productId", "K9-BD-01", "content", ChatbotService.toDocument(bulldog)),
            Map.of("productId", "FI-FW-02", "content", ChatbotService.toDocument(goldfish))));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f }));
    when(mapper.findNearestProducts(anyString(), anyInt())).thenReturn(List.of(match("FI-FW-02", 0.2)));
    when(answerWriter.isAvailable()).thenReturn(true);
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("햄스터 있어요?"),
        org.mockito.ArgumentMatchers
            .argThat(reference -> reference.contains("Bulldog") && reference.contains("Goldfish"))))
                .thenReturn(java.util.Optional.of("그 동물은 이 가게에 없어요. 대신 키우기 쉬운 금붕어가 있어요."));

    ChatReply reply = service.answer("햄스터 있어요?");

    assertThat(reply.getReply()).startsWith("그 동물은 이 가게에 없어요.");
    // 답에서 소개한 금붕어만 링크로 붙는다
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("FI-FW-02");
  }

  @Test
  void unmatchedQuestionWithoutClaudeIsOffTopic() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-BD-01", "DOGS", "Bulldog", "dog")));
    when(mapper.getEmbeddedContents()).thenReturn(List.of(Map.of("productId", "K9-BD-01", "content",
        ChatbotService.toDocument(product("K9-BD-01", "DOGS", "Bulldog", "dog")))));
    when(embeddingClient.embed(any(), eq(EmbeddingClient.InputType.QUERY))).thenReturn(List.of(new float[] { 1f }));
    when(answerWriter.isAvailable()).thenReturn(false);

    assertThat(service.answer("혼자 사는 직장인인데 키우기 쉬운 거").getReply()).isEqualTo(ChatbotMessages.OFF_TOPIC);
  }

  @Test
  void currentProductIsUsedWhenQuestionPointsAtIt() {
    when(mapper.getAllProducts()).thenReturn(
        List.of(product("K9-BD-01", "DOGS", "Bulldog", "dog"), product("K9-PO-02", "DOGS", "Poodle", "dog")));

    ChatReply reply = service.answer("이거 살까 말까 고민돼", "K9-BD-01");

    verify(embeddingClient, never()).embed(any(), any());
    assertThat(reply.getProducts()).extracting(ProductMatch::getProductId).containsExactly("K9-BD-01");
    assertThat(reply.getActions()).extracting(ChatAction::getMessage).containsExactly("불독 가격 얼마야?");
  }

  @Test
  void referenceHasPriceRangeAndDangerousAnswerDropsLinks() {
    when(mapper.getAllProducts()).thenReturn(List.of(product("K9-PO-02", "DOGS", "Poodle", "dog")));
    org.mybatis.jpetstore.domain.Item small = new org.mybatis.jpetstore.domain.Item();
    small.setListPrice(new java.math.BigDecimal("18.50"));
    org.mybatis.jpetstore.domain.Item large = new org.mybatis.jpetstore.domain.Item();
    large.setListPrice(new java.math.BigDecimal("22"));
    when(itemMapper.getItemListByProduct("K9-PO-02")).thenReturn(List.of(small, large));
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("푸들 너무 비싸다 사기네"),
        org.mockito.ArgumentMatchers.contains("가격대: $18.50 ~ $22.00")))
            .thenReturn(java.util.Optional.of("푸들은 $18.50 ~ $22.00 이에요."));
    assertThat(service.answer("푸들 너무 비싸다 사기네").getReply()).startsWith("푸들은 $18.50 ~ $22.00 이에요.");

    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.PRODUCT), eq("푸들 잡아먹어도 돼?"), anyString()))
        .thenReturn(java.util.Optional.of("SAFETY\n그렇게 하면 동물에게 위험해요."));
    ChatReply safety = service.answer("푸들 잡아먹어도 돼?");
    assertThat(safety.getReply()).isEqualTo("그렇게 하면 동물에게 위험해요.");
    assertThat(safety.getProducts()).isEmpty();
    assertThat(safety.getActions()).isEmpty();
  }

}
