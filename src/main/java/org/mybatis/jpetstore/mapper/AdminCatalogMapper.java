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

public interface AdminCatalogMapper {
  List<Map<String, Object>> products(Map<String, Object> filter);

  int countProducts(Map<String, Object> filter);

  Map<String, Object> product(String id);

  Map<String, Object> lockProduct(String id);

  List<Map<String, Object>> options(String id);

  List<Map<String, Object>> categories();

  int saveProduct(Map<String, Object> values);

  int insertProduct(Map<String, Object> values);

  int insertOption(Map<String, Object> values);

  void insertInventory(@Param("id") String id, @Param("qty") int qty);

  int saveOption(Map<String, Object> values);

  void advanceVersion(String id);

  void event(@Param("id") String id, @Param("user") String user, @Param("action") String action,
      @Param("detail") String detail, @Param("reason") String reason);

  List<Map<String, Object>> history(String id);

  Map<String, Object> totals(Map<String, Object> filter);

  List<Map<String, Object>> daily(Map<String, Object> filter);

  List<Map<String, Object>> ranking(Map<String, Object> filter);

  int rankingCount(Map<String, Object> filter);

  Map<String, Object> workload();
}
