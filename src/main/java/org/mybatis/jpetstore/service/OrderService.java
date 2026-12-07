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
package org.mybatis.jpetstore.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.domain.Sequence;
import org.mybatis.jpetstore.mapper.ItemMapper;
import org.mybatis.jpetstore.mapper.LineItemMapper;
import org.mybatis.jpetstore.mapper.OrderMapper;
import org.mybatis.jpetstore.mapper.SequenceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Class OrderService.
 */
@Service
public class OrderService {

  /** The item mapper. */
  private final ItemMapper itemMapper;
  /** The order mapper. */
  private final OrderMapper orderMapper;
  /** The sequence mapper. */
  private final SequenceMapper sequenceMapper;
  /** The line item mapper. */
  private final LineItemMapper lineItemMapper;
  @org.springframework.beans.factory.annotation.Autowired
  private QuizService quizService;

  @Transactional
  public void placeOrder(Order order, List<org.mybatis.jpetstore.domain.QuizResult> results) {
    insertOrder(order);
    java.util.Set<String> products = order.getLineItems().stream()
        .map(org.mybatis.jpetstore.domain.LineItem::getProductIdSnapshot).collect(java.util.stream.Collectors.toSet());
    quizService.validateForCheckout(products, results);
    results.forEach(result -> result.setOrderId(order.getOrderId()));
    quizService.saveQuizResults(results);
  }

  /**
   * Instantiates a new order service.
   *
   * @param itemMapper
   *          the item mapper
   * @param orderMapper
   *          the order mapper
   * @param sequenceMapper
   *          the sequence mapper
   * @param lineItemMapper
   *          the line item mapper
   */
  public OrderService(ItemMapper itemMapper, OrderMapper orderMapper, SequenceMapper sequenceMapper,
      LineItemMapper lineItemMapper) {
    this.itemMapper = itemMapper;
    this.orderMapper = orderMapper;
    this.sequenceMapper = sequenceMapper;
    this.lineItemMapper = lineItemMapper;
  }

  /**
   * Insert order.
   *
   * @param order
   *          the order
   */
  @Transactional
  public void insertOrder(Order order) {
    if (order.getLineItems().isEmpty())
      throw conflict("주문 상품이 없습니다.");
    Map<String, Integer> requested = new java.util.TreeMap<>();
    for (org.mybatis.jpetstore.domain.LineItem line : order.getLineItems()) {
      if (line.getQuantity() <= 0 || line.getQuantity() > 1000000)
        throw conflict("주문 수량을 확인하세요.");
      requested.merge(line.getItemId(), line.getQuantity(), Math::addExact);
    }
    Map<String, Integer> previous = new java.util.HashMap<>();
    java.math.BigDecimal calculated = java.math.BigDecimal.ZERO;
    for (String itemId : requested.keySet()) {
      Item current = itemMapper.lockSaleItem(itemId);
      if (current == null || current.getProduct() == null || !current.getProduct().isActive()
          || current.getListPrice() == null)
        throw conflict("판매 중지되었거나 존재하지 않는 상품입니다.");
      if (current.getBaseQuizCount() < 3 || current.isQuizReviewRequired())
        throw conflict("구매 전 기본 퀴즈 준비가 완료되지 않은 상품입니다.");
      Integer stock = itemMapper.lockInventory(itemId);
      if (stock == null || stock < requested.get(itemId))
        throw conflict("재고가 부족합니다. 장바구니의 수량을 확인하세요.");
      previous.put(itemId, stock);
      for (org.mybatis.jpetstore.domain.LineItem line : order.getLineItems())
        if (itemId.equals(line.getItemId())) {
          if (line.getUnitPrice() == null || current.getListPrice().compareTo(line.getUnitPrice()) != 0)
            throw conflict("상품 가격이 변경되었습니다. 장바구니에서 삭제 후 다시 담아 주세요.");
          line.setProductIdSnapshot(current.getProduct().getProductId());
          line.setProductNameSnapshot(current.getProduct().getName());
          line.setOptionNameSnapshot(java.util.stream.Stream
              .of(current.getAttribute1(), current.getAttribute2(), current.getAttribute3(), current.getAttribute4(),
                  current.getAttribute5())
              .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining(" ")));
          line.setSnapshotCaptured(true);
          calculated = calculated.add(line.getUnitPrice().multiply(java.math.BigDecimal.valueOf(line.getQuantity())));
        }
    }
    if (calculated.compareTo(new java.math.BigDecimal("99999999.99")) > 0)
      throw conflict("주문 총액이 허용 한도($99,999,999.99)를 초과합니다. 주문 수량을 줄여 주세요.");
    order.setTotalPrice(calculated);
    order.setOrderId(getNextId("ordernum"));
    for (String itemId : requested.keySet()) {
      if (itemMapper.updateInventoryQuantity(Map.of("itemId", itemId, "increment", requested.get(itemId))) != 1)
        throw conflict("재고가 변경되었습니다. 수량을 확인하고 다시 시도하세요.");
    }

    orderMapper.insertOrder(order);
    orderMapper.insertOrderStatus(order);
    for (String itemId : requested.keySet())
      itemMapper.recordOrderStock(itemId, order.getOrderId(), previous.get(itemId),
          previous.get(itemId) - requested.get(itemId), order.getUsername());
    order.getLineItems().forEach(lineItem -> {
      lineItem.setOrderId(order.getOrderId());
      lineItemMapper.insertLineItem(lineItem);
    });
  }

  /**
   * Gets the order.
   *
   * @param orderId
   *          the order id
   *
   * @return the order
   */
  @Transactional
  public Order getOrder(int orderId) {
    Order order = orderMapper.getOrder(orderId);
    if (order == null) {
      return null; // 없는 주문번호
    }
    order.setLineItems(lineItemMapper.getLineItemsByOrderId(orderId));

    order.getLineItems().forEach(lineItem -> {
      Item item = itemMapper.getItem(lineItem.getItemId());
      item.setQuantity(itemMapper.getInventoryQuantity(lineItem.getItemId()));
      lineItem.setItem(item);
    });

    return order;
  }

  /**
   * Gets the orders by username.
   *
   * @param username
   *          the username
   *
   * @return the orders by username
   */
  public List<Order> getOrdersByUsername(String username) {
    return orderMapper.getOrdersByUsername(username);
  }

  /**
   * Gets the next id.
   *
   * @param name
   *          the name
   *
   * @return the next id
   */
  @Transactional
  public int getNextId(String name) {
    Sequence sequence = sequenceMapper.getSequence(new Sequence(name, -1));
    if (sequence == null) {
      throw new IllegalArgumentException(
          "Error: A null sequence was returned from the database (could not get next " + name + " sequence).");
    }
    Sequence parameterObject = new Sequence(name, sequence.getNextId() + 1);
    sequenceMapper.updateSequence(parameterObject);
    return sequence.getNextId();
  }

  private org.springframework.web.server.ResponseStatusException conflict(String message) {
    return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
        message);
  }
}
