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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Voyage AI 임베딩 API 클라이언트 (기본 모델 voyage-4-lite).
 * <p>
 * 환경변수: VOYAGE_API_KEY (필수), VOYAGE_MODEL (선택, 기본 voyage-4-lite).
 */
@Service
public class VoyageEmbeddingClient implements EmbeddingClient {

  /** DB 컬럼 vector(1024) 와 같아야 한다 (03-chatbot-schema.sql). */
  public static final int DIMENSION = 1024;

  private static final String ENDPOINT = "https://api.voyageai.com/v1/embeddings";

  private final String apiKey;
  private final String model;
  private final HttpClient httpClient;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public VoyageEmbeddingClient(@Value("${VOYAGE_API_KEY:}") String apiKey,
      @Value("${VOYAGE_MODEL:voyage-4-lite}") String model) {
    this.apiKey = apiKey;
    this.model = model;
    this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  }

  @Override
  public boolean isAvailable() {
    return apiKey != null && !apiKey.isBlank();
  }

  @Override
  public String modelName() {
    return model;
  }

  @Override
  public List<float[]> embed(List<String> texts, InputType inputType) {
    if (!isAvailable()) {
      throw new ChatbotUnavailableException("VOYAGE_API_KEY 환경변수가 설정되지 않았습니다.");
    }
    try {
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("input", texts);
      body.put("model", model);
      body.put("input_type", inputType == InputType.QUERY ? "query" : "document");
      body.put("output_dimension", DIMENSION);

      HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT)).timeout(Duration.ofSeconds(30))
          .header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))).build();

      HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) {
        throw new ChatbotUnavailableException("Voyage API 오류 (HTTP " + response.statusCode() + ")");
      }
      return parseEmbeddings(objectMapper.readTree(response.body()), texts.size());
    } catch (IOException e) {
      throw new ChatbotUnavailableException("Voyage API 호출 실패: " + e.getMessage(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ChatbotUnavailableException("Voyage API 호출이 중단되었습니다.", e);
    }
  }

  /** 응답의 data[].index 순서대로 정렬해서 돌려준다. */
  static List<float[]> parseEmbeddings(JsonNode root, int expectedSize) {
    float[][] result = new float[expectedSize][];
    for (JsonNode item : root.path("data")) {
      JsonNode values = item.path("embedding");
      float[] vector = new float[values.size()];
      for (int i = 0; i < vector.length; i++) {
        vector[i] = (float) values.get(i).asDouble();
      }
      result[item.path("index").asInt()] = vector;
    }
    List<float[]> list = new ArrayList<>(expectedSize);
    for (float[] vector : result) {
      if (vector == null) {
        throw new ChatbotUnavailableException("Voyage API 응답에 임베딩이 누락되었습니다.");
      }
      list.add(vector);
    }
    return list;
  }

}
