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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.service.CatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;

class ChatbotControllerCartTest {

  private CatalogService catalogService;
  private ChatbotController controller;
  private MockHttpSession session;

  @BeforeEach
  void setUp() {
    catalogService = mock(CatalogService.class);
    controller = new ChatbotController(null, null, null, null, catalogService, null, null, null, null);
    session = new MockHttpSession();
  }

  private static Item item(String itemId, int stock) {
    Product product = new Product();
    product.setProductId("K9-BD-01");
    product.setName("Bulldog");
    Item item = new Item();
    item.setItemId(itemId);
    item.setProduct(product);
    item.setAttribute1("Male Adult");
    item.setListPrice(new BigDecimal("18.50"));
    item.setQuantity(stock);
    return item;
  }

  @Test
  void addsItemToSessionCart() {
    when(catalogService.getItem("EST-6")).thenReturn(item("EST-6", 5));

    ResponseEntity<Map<String, Object>> first = controller.addToCart(Map.of("itemId", "EST-6"), session);
    ResponseEntity<Map<String, Object>> second = controller.addToCart(Map.of("itemId", "EST-6"), session);

    assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(second.getBody()).containsEntry("cartQuantity", 2);
    Cart cart = (Cart) session.getAttribute("cart");
    assertThat(cart.containsItemId("EST-6")).isTrue();
    assertThat(cart.getNumberOfItems()).isEqualTo(1);
  }

  @Test
  void rejectsOutOfStockAndOverStock() {
    when(catalogService.getItem("EST-7")).thenReturn(item("EST-7", 0));
    when(catalogService.getItem("EST-8")).thenReturn(item("EST-8", 1));

    assertThat(controller.addToCart(Map.of("itemId", "EST-7"), session).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(controller.addToCart(Map.of("itemId", "EST-8"), session).getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(controller.addToCart(Map.of("itemId", "EST-8"), session).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void rejectsUnknownItem() {
    assertThat(controller.addToCart(Map.of("itemId", "NOPE"), session).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

}
