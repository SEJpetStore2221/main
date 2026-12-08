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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 동물 종류별 키우는 법 / 먹이 / 특징 / 잘 걸리는 병(유전 질환 포함).
 * <p>
 * 수의학 매뉴얼(MSD/Merck), 대학 연구실(Cornell, UC Davis, U of Minnesota), WSAVA, 반려동물 단체·전문 매체의 공개 자료를 찾아 한국어로 요약했다 (2026-12
 * 기준). 출처는 품목마다 sources 에 남겨 챗봇 답변 아래 링크로 보여준다. 일반 정보라 진단/치료는 수의사 상담을 안내한다.
 */
final class PetCareGuide {

  /** 한 동물의 정보. */
  static final class Entry {
    final String name;
    final String care;
    final String food;
    final String traits;
    final String health;
    final List<ChatLink> sources;

    Entry(String name, String care, String food, String traits, String health, List<ChatLink> sources) {
      this.name = name;
      this.care = care;
      this.food = food;
      this.traits = traits;
      this.health = health;
      this.sources = sources;
    }
  }

  private static final Map<String, Entry> GUIDES = new LinkedHashMap<>();

  private static ChatLink src(String label, String url) {
    return new ChatLink("출처: " + label, url);
  }

  static {
    // ---- 개 ----
    GUIDES.put("K9-BD-01", new Entry("불독", "더위와 격한 운동에 약해요. 시원한 실내에서 짧게 자주 산책하고, 얼굴 주름은 매일 닦고 잘 말려 주세요.",
        "체중이 늘면 숨쉬기와 관절이 더 힘들어지므로 정해진 양의 사료로 체중을 관리해 주세요.", "순하고 사람을 좋아하는 성격이에요. 평균 수명은 8~10년 정도예요.",
        "짧은 코 때문에 생기는 호흡 곤란(단두종 기도 증후군), 주름 피부염, 체리아이(제3안검샘 탈출), 안검내반, 고관절 이형성증이 잘 생겨요. 머리가 커서 제왕절개로 출산하는 경우가 많아요.",
        List.of(src("Canadian Veterinary Medical Association",
            "https://canadianveterinarians.net/related-resources/inherited-health-disorders-of-the-english-british-bulldog"),
            src("PDSA",
                "https://www.pdsa.org.uk/pet-help-and-advice/looking-after-your-pet/puppies-dogs/medium-dogs/bulldog"))));
    GUIDES.put("K9-PO-02", new Entry("푸들",
        "털이 잘 안 빠지는 대신 계속 자라서 4~8주마다 미용과 매일 빗질이 필요해요. 영리해서 산책과 놀이, 훈련으로 머리를 쓰게 해 주세요.",
        "몸 크기(토이/미니어처/스탠더드)에 맞는 사료를 정해진 양만 주세요.", "매우 영리하고 훈련이 잘 되며 사람과 함께하는 걸 좋아해요. 평균 수명은 12~15년 정도예요.",
        "애디슨병(부신 기능 저하, 평생 호르몬 치료), 진행성 망막 위축증(PRA, 서서히 시력 저하) 같은 유전 질환이 알려져 있어요. 작은 푸들은 슬개골 탈구도 주의하세요.",
        List.of(src("University of Minnesota Canine Genetics Lab",
            "https://vetmed.umn.edu/research/research-labs/canine-genetics-lab/canine-genetics-research/addisons-disease-genetics-study-in-standard-poodles"),
            src("A-Z Animals", "https://a-z-animals.com/blog/common-poodle-health-problems-concerns"))));
    GUIDES.put("K9-DL-01",
        new Entry("달마시안", "활동량이 아주 많아 매일 충분히 달리고 산책해야 해요. 물을 많이 마시게 하고 소변을 자주 보게 해 주세요.",
            "요산을 잘 분해하지 못해 요산염 결석이 생기기 쉬워요. 퓨린(내장, 일부 생선 등)이 많은 음식을 피하고, 필요하면 수의사와 저퓨린 식단을 정하세요.",
            "에너지가 넘치고 사람을 잘 따르는 견종이에요. 평균 수명은 11~13년 정도예요.",
            "유전성 난청(점무늬와 관련, 생후 7주 전 BAER 청력 검사 권장)과 요산염 방광 결석이 대표적이에요. 결석 관련 DNA 검사도 있어요.",
            List.of(src("WSAVA", "https://wsava.org/updates/dog-breeds-meet-the-dalmatians-update-your-knowledge/"),
                src("University of Guelph Pet Nutrition",
                    "https://ovcpetnutrition.uoguelph.ca/2021/06/28/10-1-nutritional-considerations-for-dalmatians"))));
    GUIDES.put("K9-RT-01", new Entry("골든 리트리버", "매일 1시간 이상 산책과 놀이가 필요하고, 털이 많이 빠져 자주 빗어 주세요.",
        "살이 찌기 쉬워 관절에 부담이 가요. 대형견용 사료를 정량 급여하고 간식은 줄여 주세요.", "온순하고 사람을 좋아해 가족견으로 인기가 많아요. 평균 수명은 10~12년 정도예요.",
        "고관절·팔꿈치 이형성증이 가장 흔하고, 혈관육종 같은 암과 대동맥판 하부 협착증(유전성 심장병)도 알려져 있어요.",
        List.of(src("WSAVA", "https://wsava.org/updates/dog-breeds-what-you-need-to-know-about-the-golden-retriever/"),
            src("DogWellNet",
                "https://dogwellnet.com/content/health-and-breeding/breeds/breed-specific-health-reports/get-a-grihp-on-golden-retrievers-r729/"))));
    GUIDES.put("K9-RT-02", new Entry("래브라도 리트리버", "활동적이라 매일 충분한 운동과 물놀이·공놀이를 좋아해요. 털갈이 철에는 빗질을 자주 해 주세요.",
        "식욕이 강해 비만이 되기 쉬워요. 정량 급여하고 체중을 자주 확인하세요.", "친화적이고 훈련이 잘 돼 안내견으로도 많이 활동해요. 평균 수명은 10~12년 정도예요.",
        "고관절·팔꿈치 이형성증, 진행성 망막 위축증(PRA), 운동 유발성 허탈(EIC: 격한 운동 중 쓰러짐), 유전성 근병증이 알려져 있어요.", List.of(src("Purina Pro Club",
            "https://www.purinaproclub.com/pro-resources/learning-hub/breeding/labrador-retriever-chic-health"))));
    GUIDES.put("K9-CW-01", new Entry("치와와", "몸이 작아 추위에 약하고 다치기 쉬워요. 높은 곳에서 뛰어내리지 않게 하고 겨울엔 옷을 입혀 주세요.",
        "어린 강아지는 저혈당이 오기 쉬워 하루 여러 번 조금씩 나눠 먹여 주세요.", "몸은 작지만 용감하고 주인에게 애착이 강해요. 평균 수명은 14~16년 정도로 오래 사는 견종이에요.",
        "슬개골 탈구(무릎뼈가 빠짐, 유전될 수 있음)와 어린 시기의 저혈당(비틀거림, 심하면 경련)이 대표적이에요.",
        List.of(src("Dummies (Chihuahuas For Dummies)",
            "https://www.dummies.com/article/home-auto-hobbies/pets/dogs/breeds/chihuahuas/dealing-with-your-chihuahuas-health-issues-199422/"),
            src("Wisdom Panel", "https://www.wisdompanel.com/en-us/blog/small-dog-health-problems"))));
    // ---- 고양이 ----
    GUIDES.put("FL-DLH-02",
        new Entry("페르시안", "긴 털이 잘 엉켜 매일 빗질이 필요해요. 납작한 얼굴이라 눈물 자국과 눈가를 자주 닦아 주세요.",
            "고양이 전용 사료와 충분한 물을 주세요. 신장 건강을 위해 습식 사료를 섞으면 수분 섭취에 도움이 돼요.",
            "조용하고 느긋한 성격이라 실내 생활에 잘 맞아요. 고양이의 평균 수명은 15년 내외예요.",
            "다낭성 신장병(PKD, 상염색체 우성 유전)이 잘 알려져 있어요. 페르시안의 37% 이상이 가진다는 추정이 있어, 초음파·유전자 검사를 받은 부모묘인지 확인하세요.",
            List.of(src("Cornell Feline Health Center", "https://www.vet.cornell.edu/node/4059"),
                src("UC Davis Veterinary Genetics Lab", "https://vgl.ucdavis.edu/test/pkd1-cat"))));
    GUIDES.put("FL-DSH-01", new Entry("맹크스", "꼬리가 없거나 짧은 고양이예요. 배변 상태(변비, 실금)를 자주 살펴 주세요.",
        "고양이 전용 사료와 충분한 물, 변비 예방을 위한 섬유질 관리가 좋아요.", "뒷다리가 길어 점프를 잘하고, 장난스럽고 사람을 잘 따라요. 고양이의 평균 수명은 15년 내외예요.",
        "꼬리를 없게 만드는 유전자(M 유전자, 상염색체 우성) 때문에 척추·척수 기형인 '맹크스 증후군'(변비, 실금, 뒷다리 마비)이 생길 수 있어요. 완치는 없지만 가벼우면 잘 지낼 수 있어요.",
        List.of(src("PetMD", "https://www.petmd.com/cat/conditions/genetic/manx-syndrome-cats"),
            src("UFAW", "https://www.ufaw.org.uk/cats/manx-manx-syndrome"))));
    // ---- 새 ----
    GUIDES.put("AV-CB-01", new Entry("아마존 앵무새", "넓은 케이지와 매일 케이지 밖 놀이 시간, 장난감이 필요해요. 수명이 수십 년이라 오래 함께할 각오가 필요해요.",
        "씨앗 위주 식단은 비타민 A 부족과 비만을 부르기 쉬워요. 펠릿 60~70%에 채소·과일(고구마, 브로콜리, 잎채소 등)을 더해 주세요. 비타민 보충제는 수의사와 상의하세요.",
        "말을 잘 따라 하고 사람과 어울리기를 좋아해요. 50년 넘게 살 수도 있어요.", "비타민 A·칼슘 결핍과 비만(지방간, 관절염, 동맥경화로 이어짐)이 흔해요.",
        List.of(src("VCA Animal Hospitals", "https://vcahospitals.com/roberts/know-your-pet/amazon-parrots-feeding"),
            src("MSD Veterinary Manual",
                "https://www.msdvetmanual.com/bird-owners/disorders-and-diseases-of-birds/nutritional-disorders-of-pet-birds"))));
    GUIDES.put("AV-SB-02",
        new Entry("핀치", "무리 생활을 하는 새라 두 마리 이상 함께 키워 주세요. 높이보다 옆으로 넓은 케이지(한 쌍 기준 약 60×45×45cm 이상)가 좋아요.",
            "핀치용 씨앗·펠릿에 잎채소, 삶은 달걀, 수수(좁쌀) 이삭을 곁들이고, 칼슘 공급용 갑오징어뼈(커틀본)를 늘 넣어 주세요.",
            "작고 활발하며 서로 지저귀며 지내요. 손에 올리는 새보다는 보고 즐기는 새예요. 평균 수명은 5~10년 정도예요.",
            "칼슘 부족(특히 알을 낳을 때)을 주의하세요. 번식을 원하지 않으면 둥지를 넣지 마세요(번식이 아주 잘 돼요).",
            List.of(
                src("Chewy Finch Care Sheet", "https://www.chewy.com/education/bird/canary-and-finch/finch-care-sheet"),
                src("PetMD", "https://www.petmd.com/bird/care/all-about-finches-and-canaries"))));
    // ---- 물고기 ----
    GUIDES.put("FI-FW-01",
        new Entry("비단잉어(코이)", "크게 자라 수조보다는 큰 연못이 필요해요(한 마리당 약 900L 권장). 여과기를 강하게 쓰고 물을 자주 갈아 주세요.",
            "잉어·금붕어 전용 사료를 주세요(다른 민물고기보다 탄수화물이 더 필요해요).", "사람을 알아보고 수십 년을 사는 관상어예요.",
            "대부분의 병은 수질 악화(암모니아, 아질산)에서 시작돼요. 새로 들인 물고기는 따로 격리한 뒤 합사하세요.",
            List.of(
                src("MSD Veterinary Manual",
                    "https://www.msdvetmanual.com/veterinary/all-other-pets/fish/routine-health-care-of-fish"),
                src("PetSmart", "https://www.petsmart.com/learning-center/fish-care/goldfish-and-koi-care-guide"))));
    GUIDES.put("FI-FW-02",
        new Entry("금붕어", "어항이 작으면 금방 병들어요. 한 마리당 약 75L(20갤런) 이상, 세 마리 이상 함께 키우고 여과기를 써 주세요. 수돗물은 염소를 제거하고 넣으세요.",
            "금붕어 전용 사료를 조금씩 주세요. 배설물이 많아 과식은 수질을 망쳐요.", "생각보다 크게 자라고 10년 넘게 살 수 있어요.",
            "수질 악화로 생기는 병이 대부분이에요. pH, 암모니아, 아질산, 질산염을 키트로 정기 검사하세요.",
            List.of(
                src("MSD Veterinary Manual",
                    "https://www.msdvetmanual.com/veterinary/all-other-pets/fish/routine-health-care-of-fish"),
                src("PetSmart", "https://www.petsmart.com/learning-center/fish-care/goldfish-and-koi-care-guide"))));
    GUIDES.put("FI-SW-01", new Entry("엔젤피시",
        "이 상점의 엔젤피시는 바닷물(해수어) 품목이에요. 해수 엔젤피시는 큰 해수 수조와 안정적인 수질이 필요해 초보자에게 어려워요. (민물 엔젤피시는 높이가 있는 수조, 24~28℃, pH 6.5~7.5)",
        "종에 맞는 해수어 사료, 해면·해조류가 든 먹이를 주세요.", "우아하지만 영역 다툼을 할 수 있어 합사할 물고기를 신중히 고르세요. 잘 관리하면 10년 넘게 살아요.",
        "수질 변화에 민감해요. 새 물고기는 격리 후 합사하세요.",
        List.of(
            src("Petco Marine Angelfish Care Sheet",
                "https://www.petco.com/pet-education/caresheets/large-marine-angelfish"),
            src("Petco Freshwater Angelfish Care Sheet",
                "https://www.petco.com/pet-education/caresheets/freshwater-angelfish"))));
    GUIDES.put("FI-SW-02",
        new Entry("타이거 상어", "다 자라면 몸길이 3~5m에 이르는 대형 상어라 가정 수조에서는 키울 수 없어요. 대형 수족관 시설에서만 다룰 수 있어요.",
            "야생에서는 물고기, 거북, 바다새 등 거의 무엇이든 먹는 최상위 포식자예요.", "줄무늬가 있어 '타이거'라는 이름이 붙었고, 사람에게 위험할 수 있는 상어예요.",
            "가정 사육용 질병 정보는 해당되지 않아요. 반려동물로는 권하지 않아요.",
            List.of(
                src("Florida Museum", "https://www.floridamuseum.ufl.edu/discover-fish/species-profiles/tiger-shark/"),
                src("Georgia Aquarium", "https://www.georgiaaquarium.org/animal/tiger-shark/"))));
    // ---- 파충류 ----
    GUIDES.put("RP-LI-02", new Entry("이구아나",
        "UVB 조명이 꼭 필요해요(유리·플라스틱은 UVB를 막아요). 약 30~46cm 거리에서 하루 12시간 켜고, 온도는 24~35℃로 맞춰 주세요.",
        "초식성이에요. 잎채소 위주로, 칼슘:인 비율이 약 2:1이 되게 주세요.", "다 자라면 1.5m 넘게 커져 넓은 사육장이 필요해요. 잘 키우면 15~20년 정도 살아요.",
        "UVB나 칼슘이 부족하면 대사성 골질환(뼈 변형, 심하면 사망)이 생겨요.",
        List.of(src("PetMD Green Iguana Care Sheet", "https://www.petmd.com/reptile/green-iguana-care-sheet"), src(
            "Merck Veterinary Manual",
            "https://www.merckvetmanual.com/management-and-nutrition/nutrition-exotic-and-zoo-animals/nutrition-in-reptiles"))));
    GUIDES.put("RP-SN-01",
        new Entry("방울뱀", "독사예요. 많은 지역에서 개인 사육에 허가가 필요하거나 금지되어 있고, 전문가도 반려동물로 권하지 않아요. 키우기 전에 지역 법규를 꼭 확인하세요.",
            "쥐 같은 작은 설치류를 먹어요.", "꼬리 끝 방울을 흔들어 경고 소리를 내요.", "물리면 생명이 위험할 수 있어, 사육자는 해독제 접근성과 배상 책임까지 대비해야 해요.",
            List.of(
                src("Pennsylvania Fish and Boat Commission",
                    "https://www.fishandboat.com/FAQs/Pages/Amphibians-Reptiles.aspx"),
                src("Reptiles Magazine", "https://reptilesmagazine.com/?p=5755"))));
  }

  private PetCareGuide() {
  }

  /** 상품마다 [키우는 법·특징 보기] 버튼 (정보가 있는 상품만, 최대 3개). 누르면 키우는 법과 특징을 묻는 질문이 간다. */
  static List<ChatAction> infoActions(List<String> productIds) {
    List<ChatAction> actions = new ArrayList<>();
    for (String productId : productIds) {
      Entry entry = GUIDES.get(productId);
      if (entry != null && actions.size() < 3) {
        actions.add(new ChatAction(ChatbotMessages.infoButtonLabel(entry.name),
            ChatbotMessages.infoButtonQuestion(entry.name)));
      }
    }
    return actions;
  }

  /** 상품 ID 의 정보 (없으면 null). */
  static Entry of(String productId) {
    return productId == null ? null : GUIDES.get(productId);
  }

}
