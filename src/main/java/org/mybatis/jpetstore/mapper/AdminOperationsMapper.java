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
package org.mybatis.jpetstore.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;
import org.mybatis.jpetstore.domain.Order;

public interface AdminOperationsMapper {
  List<Order> orders(Map<String, Object> filter);

  int countOrders(Map<String, Object> filter);

  Map<String, Object> orderSummary(Map<String, Object> filter);

  Order order(int id);

  Integer lockOrder(int id);

  int changeOrder(@Param("id") int id, @Param("status") String status);

  void orderEvent(@Param("id") int id, @Param("previous") String previous, @Param("next") String next,
      @Param("actor") String actor, @Param("reason") String reason);

  List<Map<String, Object>> orderLines(int id);

  List<Map<String, Object>> orderHistory(int id);

  List<Map<String, Object>> inventory(Map<String, Object> filter);

  int countInventory(Map<String, Object> filter);

  Map<String, Object> stock(String id);

  Map<String, Object> lockStock(String id);

  int changeStock(@Param("id") String id, @Param("qty") int qty, @Param("version") long version);

  void stockEvent(@Param("id") String id, @Param("previous") int previous, @Param("next") int next,
      @Param("actor") String actor, @Param("reason") String reason);

  List<Map<String, Object>> stockHistory(String id);
}
