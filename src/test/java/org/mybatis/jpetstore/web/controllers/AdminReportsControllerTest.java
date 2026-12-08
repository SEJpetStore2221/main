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
package org.mybatis.jpetstore.web.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AdminCatalogService;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

class AdminReportsControllerTest {
  private final AdminCatalogService service = mock(AdminCatalogService.class);
  private final AdminController controller = new AdminController(service);

  private MockHttpSession session() {
    Account account = new Account();
    account.setUsername("admin");
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    return session;
  }

  @Test
  void dashboardAndSalesDefaultToSevenSeoulDates() {
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    when(service.period(eq("admin"), anyString(), anyString())).thenReturn(Map.of());
    when(service.report(eq("admin"), anyMap(), eq(1))).thenReturn(Map.of("rankingCount", 0));
    controller.index(Map.of(), session(), new ExtendedModelMap());
    controller.index(Map.of(), session(), new ExtendedModelMap());
    verify(service, times(2)).period("admin", today.minusDays(6).toString(), today.toString());
  }

  @Test
  void dailyPaginationIsNewestFirstAndDoesNotSliceChartOrRanking() {
    List<Map<String, Object>> daily = new ArrayList<>();
    LocalDate start = LocalDate.of(2026, 11, 1);
    for (int i = 0; i < 45; i++)
      daily.add(Map.of("day", start.plusDays(i).toString(), "orders", 0, "amount", 0));
    Map<String, Object> filter = Map.of("from", "2026-11-01", "to", "2026-12-15");
    when(service.period("admin", "2026-11-01", "2026-12-15")).thenReturn(filter);
    when(service.report("admin", filter, 2)).thenReturn(Map.of("daily", daily, "rankingCount", 25));
    ExtendedModelMap model = new ExtendedModelMap();
    controller.index(Map.of("from", "2026-11-01", "to", "2026-12-15", "page", "2", "dailyPage", "2"), session(), model);
    assertThat(model.get("daily")).isSameAs(daily);
    List<?> rows = (List<?>) model.get("dailyRows");
    assertThat(rows).hasSize(20);
    assertThat(rows.get(0)).isEqualTo(daily.get(24));
    assertThat(rows.get(19)).isEqualTo(daily.get(5));
    assertThat(model).containsEntry("page", 2).containsEntry("dailyPage", 2).containsEntry("dailyPages", 3)
        .containsEntry("dailyStart", 21).containsEntry("dailyEnd", 40).containsEntry("dailyOpen", true);
    controller.index(Map.of("from", "2026-11-01", "to", "2026-12-15", "page", "2", "dailyPage", "999"), session(),
        model);
    assertThat((List<?>) model.get("dailyRows")).hasSize(5);
    assertThat(model).containsEntry("dailyPage", 3).containsEntry("dailyEnd", 45);
  }

  @Test
  void invalidDailyPageIsRejected() {
    when(service.period(anyString(), anyString(), anyString())).thenReturn(Map.of());
    assertThatThrownBy(() -> controller.index(Map.of("dailyPage", "0"), session(), new ExtendedModelMap()))
        .isInstanceOf(ResponseStatusException.class);
    verify(service, never()).report(anyString(), anyMap(), anyInt());
  }

  @Test
  void rankingNavigationDoesNotForceDailyTableOpen() {
    when(service.period(anyString(), anyString(), anyString())).thenReturn(Map.of());
    when(service.report(anyString(), anyMap(), anyInt())).thenReturn(Map.of("rankingCount", 25));
    ExtendedModelMap model = new ExtendedModelMap();
    controller.index(Map.of("page", "2", "dailyPage", "1", "dailyOpen", "false"), session(), model);
    assertThat(model).containsEntry("dailyOpen", false);
    controller.index(Map.of("page", "2", "dailyPage", "1", "dailyOpen", "true"), session(), model);
    assertThat(model).containsEntry("dailyOpen", true);
  }

  @Test
  void oldSalesAddressRedirectsWithPeriodAndPage() {
    org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap redirect = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
    assertThat(
        controller.sales(Map.of("from", "2026-11-01", "to", "2026-12-01", "page", "2", "dailyOpen", "false"), redirect))
            .isEqualTo("redirect:/admin/");
    assertThat(redirect).containsEntry("from", "2026-11-01").containsEntry("to", "2026-12-01")
        .containsEntry("page", "2").containsEntry("dailyOpen", "false");
  }
}
