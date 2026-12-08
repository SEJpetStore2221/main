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

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.LineItem;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.domain.Sequence;
import org.mybatis.jpetstore.mapper.ItemMapper;
import org.mybatis.jpetstore.mapper.LineItemMapper;
import org.mybatis.jpetstore.mapper.OrderMapper;
import org.mybatis.jpetstore.mapper.SequenceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The Class OrderService.
 */
@Service
public class OrderService {

  /** Largest quantity of one item in one order. */
  private static final int MAX_LINE_QUANTITY = 1000000;
  /** Largest order total the orders table can store. */
  private static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("99999999.99");

  /** The item mapper. */
  private final ItemMapper itemMapper;
  /** The order mapper. */
  private final OrderMapper orderMapper;
  /** The sequence mapper. */
  private final SequenceMapper sequenceMapper;
  /** The line item mapper. */
  private final LineItemMapper lineItemMapper;
  /** The quiz service, which checks and saves the pre-purchase quiz of an order. */
  private QuizService quizService;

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

  @Autowired
  public void setQuizService(QuizService quizService) {
    this.quizService = quizService;
  }

  /**
   * Places an order with the pre-purchase quiz results of its animals. The order and the results are saved together, or
   * nothing is saved if the quiz no longer matches the products.
   *
   * @param order
   *          the order
   * @param results
   *          the quiz results (their order id is set here)
   */
  @Transactional
  public void placeOrder(Order order, List<QuizResult> results) {
    insertOrder(order);
    Set<String> products = order.getLineItems().stream().map(LineItem::getProductIdSnapshot)
        .collect(Collectors.toSet());
    quizService.validateForCheckout(products, results);
    results.forEach(result -> result.setOrderId(order.getOrderId()));
    quizService.saveQuizResults(results);
  }

  /**
   * Insert order. Checks each item is still on sale at the cart price with enough stock, then takes the stock and saves
   * the order with a snapshot of each line's product.
   *
   * @param order
   *          the order
   */
  @Transactional
  public void insertOrder(Order order) {
    Map<String, Integer> requested = requestedQuantities(order);
    Map<String, Integer> previousStock = new HashMap<>();
    BigDecimal total = BigDecimal.ZERO;
    for (Map.Entry<String, Integer> request : requested.entrySet()) {
      String itemId = request.getKey();
      Item current = lockSaleItem(itemId);
      previousStock.put(itemId, lockStock(itemId, request.getValue()));
      for (LineItem line : order.getLineItems()) {
        if (itemId.equals(line.getItemId())) {
          captureSnapshot(line, current);
          total = total.add(line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
        }
      }
    }
    if (total.compareTo(MAX_ORDER_TOTAL) > 0) {
      throw conflict("주문 총액이 허용 한도($99,999,999.99)를 초과합니다. 주문 수량을 줄여 주세요.");
    }
    order.setTotalPrice(total);
    order.setOrderId(getNextId("ordernum"));
    requested.forEach((itemId, quantity) -> {
      if (itemMapper.updateInventoryQuantity(Map.of("itemId", itemId, "increment", quantity)) != 1) {
        throw conflict("재고가 변경되었습니다. 수량을 확인하고 다시 시도하세요.");
      }
    });

    orderMapper.insertOrder(order);
    orderMapper.insertOrderStatus(order);
    requested.forEach((itemId, quantity) -> itemMapper.recordOrderStock(itemId, order.getOrderId(),
        previousStock.get(itemId), previousStock.get(itemId) - quantity, order.getUsername()));
    order.getLineItems().forEach(lineItem -> {
      lineItem.setOrderId(order.getOrderId());
      lineItemMapper.insertLineItem(lineItem);
    });
  }

  /**
   * Total quantity of each item in the order, sorted by item id so rows are always locked in the same order.
   */
  private Map<String, Integer> requestedQuantities(Order order) {
    if (order.getLineItems().isEmpty()) {
      throw conflict("주문 상품이 없습니다.");
    }
    Map<String, Integer> requested = new TreeMap<>();
    for (LineItem line : order.getLineItems()) {
      if (line.getQuantity() <= 0 || line.getQuantity() > MAX_LINE_QUANTITY) {
        throw conflict("주문 수량을 확인하세요.");
      }
      requested.merge(line.getItemId(), line.getQuantity(), Math::addExact);
    }
    return requested;
  }

  /**
   * Locks the item and checks it can be sold: the product is on sale and its base quiz is ready.
   */
  private Item lockSaleItem(String itemId) {
    Item current = itemMapper.lockSaleItem(itemId);
    if (current == null || current.getProduct() == null || !current.getProduct().isActive()
        || current.getListPrice() == null) {
      throw conflict("판매 중지되었거나 존재하지 않는 상품입니다.");
    }
    if (current.getBaseQuizCount() < QuizService.QUESTIONS_PER_ANIMAL || current.isQuizReviewRequired()) {
      throw conflict("구매 전 기본 퀴즈 준비가 완료되지 않은 상품입니다.");
    }
    return current;
  }

  /**
   * Locks the item's stock and checks it covers the quantity.
   *
   * @return the stock before the order
   */
  private int lockStock(String itemId, int quantity) {
    Integer stock = itemMapper.lockInventory(itemId);
    if (stock == null || stock < quantity) {
      throw conflict("재고가 부족합니다. 장바구니의 수량을 확인하세요.");
    }
    return stock;
  }

  /**
   * Checks the line still has the item's price and keeps the product and option names as they are now.
   */
  private void captureSnapshot(LineItem line, Item current) {
    if (line.getUnitPrice() == null || current.getListPrice().compareTo(line.getUnitPrice()) != 0) {
      throw conflict("상품 가격이 변경되었습니다. 장바구니에서 삭제 후 다시 담아 주세요.");
    }
    line.setProductIdSnapshot(current.getProduct().getProductId());
    line.setProductNameSnapshot(current.getProduct().getName());
    line.setOptionNameSnapshot(Stream.of(current.getAttribute1(), current.getAttribute2(), current.getAttribute3(),
        current.getAttribute4(), current.getAttribute5()).filter(Objects::nonNull).collect(Collectors.joining(" ")));
    line.setSnapshotCaptured(true);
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

  private ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
