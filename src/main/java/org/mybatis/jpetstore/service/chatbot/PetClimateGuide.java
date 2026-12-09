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
import java.util.List;
import java.util.Map;

/**
 * 동물 종류별 알맞은 온도·습도 (물고기는 수온·염도).
 * <p>
 * 수의학 매뉴얼(MSD), 대학(Purdue, Auburn), 수의사가 쓰거나 검토한 글(PetMD, Chewy), RSPCA, 전문 매장(PetSmart) 페이지를 직접 읽고 확인한 수치만 적었다
 * (2026-12 기준). 공신력 있는 자료에서 수치를 확인하지 못한 항목(예: 앵무새 습도)은 수치를 지어내지 않고 "확인된 권장 수치가 없어요"로 남긴다. ℉ 로 나온 수치는 ℃ 로 바꿔 반올림했다.
 */
final class PetClimateGuide {

  /** 한 동물의 온도·습도 정보. */
  static final class Entry {
    final String text;
    final List<ChatLink> sources;

    Entry(String text, List<ChatLink> sources) {
      this.text = text;
      this.sources = sources;
    }
  }

  private static final Map<String, Entry> GUIDES = new HashMap<>();

  private static ChatLink src(String label, String url) {
    return new ChatLink("출처: " + label, url);
  }

  // ---- 공통 문장과 출처 ----

  private static final String DOG = "개가 스스로 체온을 쉽게 유지하는 온도는 약 20~30℃예요. 습도는 30~70%로 유지하고, 더울수록 습도를 낮춰 주세요. "
      + "습도가 높으면 더 덥게 느껴지고 헐떡여서 열을 식히기도 어려워 더위로 인한 병 위험이 커져요. 환기가 안 되는 좁은 곳에 두지 마세요.";
  private static final ChatLink PURDUE = src("Purdue University Canine Welfare Science",
      "https://caninewelfare.centers.purdue.edu/resource/environmental-sources-of-stress-for-kenneled-dogs-temperature-and-ventilation/");
  private static final ChatLink AUBURN = src("Auburn University College of Veterinary Medicine",
      "https://www.vetmed.auburn.edu/blog/cvm-news/how-hot-is-too-hot-auburn-veterinarian-provides-insight-into-warning-signs-of-heat-stress-in-pets");

  private static final String CAT = "대부분의 고양이는 실내 온도 약 18~24℃에서 편안해요(PetMD 는 건강한 성묘 기준 약 20~27℃로 안내해요). "
      + "38℃가 넘는 환경은 너무 더워요. 습도는 확인된 권장 수치가 없지만, 습하면 덜 더운 날도 위험할 수 있어요(약 29℃의 습한 날이 38℃의 건조한 날만큼 위험할 수 있어요).";
  private static final ChatLink CHEWY_CAT = src("Chewy (수의사 검토)",
      "https://www.chewy.com/education/cat/health-and-wellness/how-hot-is-too-hot-for-cats");
  private static final ChatLink PETMD_CAT = src("PetMD (수의사 작성)",
      "https://www.petmd.com/cat/general-health/how-hot-is-too-hot-for-cats");

  private static final String BIRD_HOT = "새가 입을 벌려 헐떡이거나 날개를 벌리고 있으면 너무 더운 거예요.";
  private static final ChatLink MSD_BIRD = src("MSD Veterinary Manual",
      "https://www.msdvetmanual.com/bird-owners/disorders-and-diseases-of-birds/introduction-to-disorders-and-diseases-of-pet-birds");

  private static final ChatLink PETSMART_FISH = src("PetSmart",
      "https://www.petsmart.com/learning-center/fish-care/goldfish-and-koi-care-guide");
  private static final ChatLink MSD_FISH = src("MSD Veterinary Manual",
      "https://www.msdvetmanual.com/all-other-pets/fish/providing-a-home-for-fish");

  static {
    // ---- 개 ----
    GUIDES.put("K9-BD-01",
        new Entry(DOG + " 불독은 코가 짧은 단두종이라 헐떡여서 열을 식히는 능력이 떨어져 더위로 인한 병에 특히 잘 걸려요. " + "더운 날 차 안에 두거나 햇볕 아래 묶어 두지 마세요.",
            List.of(PURDUE, AUBURN)));
    for (String dog : List.of("K9-PO-02", "K9-DL-01", "K9-RT-01", "K9-RT-02", "K9-CW-01")) {
      GUIDES.put(dog, new Entry(DOG, List.of(PURDUE)));
    }
    // ---- 고양이 ----
    GUIDES.put("FL-DLH-02",
        new Entry(CAT + " 페르시안은 얼굴이 납작해 코 안 통로가 짧아서 다른 고양이보다 몸을 식히기 어려워요.", List.of(CHEWY_CAT, PETMD_CAT)));
    GUIDES.put("FL-DSH-01", new Entry(CAT, List.of(CHEWY_CAT, PETMD_CAT)));
    // ---- 새 ----
    GUIDES.put("AV-CB-01", new Entry(
        "아마존 앵무새 같은 대형 앵무새는 약 18~27℃의 일반 가정 온도에서 편안해요. 온도가 갑자기 크게 바뀌지 않게 해 주세요. 습도는 확인된 권장 수치가 없어요. " + BIRD_HOT,
        List.of(src("PetMD 대형 앵무새 사육 안내 (수의사 작성)", "https://www.petmd.com/bird/large-hookbill-care-sheet"), MSD_BIRD)));
    GUIDES.put("AV-SB-02",
        new Entry(
            "약 18~27℃의 일반 가정 온도에서 편안해요. 온도가 갑자기 크게 바뀌지 않게 하고, 새장은 바닥에서 띄워 찬바람이 들지 않는 밝은 곳에 두되 에어컨 가까이와 직사광선은 피해 주세요. "
                + "습도는 확인된 권장 수치가 없어요. " + BIRD_HOT,
            List.of(src("PetMD 핀치 사육 안내 (수의사 작성)", "https://www.petmd.com/bird/care/all-about-finches-and-canaries"),
                src("Chewy (수의사 검토)", "https://www.chewy.com/education/bird/canary-and-finch/finch-care-sheet"),
                MSD_BIRD)));
    // ---- 물고기 (공기 습도는 해당되지 않는다) ----
    GUIDES.put("FI-FW-01", new Entry("물에 사는 동물이라 공기 습도보다 수온이 중요해요. 알맞은 수온은 약 18~24℃예요.", List.of(PETSMART_FISH)));
    GUIDES.put("FI-FW-02",
        new Entry(
            "물에 사는 동물이라 공기 습도보다 수온이 중요해요. 알맞은 수온은 약 18~24℃의 시원한 물이에요(RSPCA 는 20~24℃로 안내해요). "
                + "따뜻한 열대어 수조에는 맞지 않고, 수온이 하루에 약 1℃(2℉) 넘게 바뀌지 않게 해 주세요. 수온이 8℃ 아래로 떨어지면 먹이를 줄이세요.",
            List.of(src("PetMD 금붕어 사육 안내 (수의사 작성)", "https://www.petmd.com/fish/goldfish-care-sheet"),
                src("RSPCA Australia", "https://kb.rspca.org.au/knowledge-base/how-should-i-care-for-my-goldfish/"),
                PETSMART_FISH)));
    GUIDES.put("FI-SW-01",
        new Entry("물에 사는 동물이라 공기 습도보다 수온과 염도가 중요해요. 열대 해수어라 수조 히터가 필요하고, 바닷물 염도는 보통 30~33ppt(물 1kg에 소금 30~33g)로 맞춰요. "
            + "수온은 종마다 알맞은 범위가 달라 키울 종에 맞춰 정해 주세요.", List.of(MSD_FISH)));
    GUIDES.put("FI-SW-02",
        new Entry("전 세계의 열대·온대 바다에 살고, 따뜻한 계절에는 온대 바다로 왔다가 겨울에는 열대 바다로 돌아가요. 가정 수조에서는 키울 수 없어 가정용 수온 기준은 없어요.", List.of(
            src("Florida Museum", "https://www.floridamuseum.ufl.edu/discover-fish/species-profiles/tiger-shark/"))));
    // ---- 파충류 ----
    GUIDES.put("RP-LI-02", new Entry(
        "사육장 공기 온도는 약 29~33℃로 하고, 일광욕 자리는 이보다 약 5℃ 높게, 밤에는 약 5℃ 낮게 해 주세요. "
            + "습도는 약 60~85%(PetMD 는 70~90%)로 높게 유지하고, 허물을 벗을 때는 더 높은 습도가 필요해요. 습도계로 확인하세요.",
        List.of(
            src("MSD Veterinary Manual 파충류 사육 조건표",
                "https://www.msdvetmanual.com/multimedia/table/important-husbandry-requirements-for-selected-reptiles"),
            src("PetMD 이구아나 사육 안내 (수의사 작성)", "https://www.petmd.com/reptile/green-iguana-care-sheet"))));
    GUIDES.put("RP-SN-01", new Entry("독사라 개인 사육을 권하지 않아, 가정 사육용 온도·습도 기준은 안내하지 않아요.", List.of()));
  }

  private PetClimateGuide() {
  }

  /** 상품 ID 의 온도·습도 정보 (없으면 null). */
  static Entry of(String productId) {
    return productId == null ? null : GUIDES.get(productId);
  }

  /** 정보가 있는 상품 ID 들 (테스트용). */
  static List<String> productIds() {
    return new ArrayList<>(GUIDES.keySet());
  }

}
