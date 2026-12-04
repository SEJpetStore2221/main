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

import javax.sql.DataSource;

import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The Class MapperTestContext.
 */
@Configuration
@MapperScan("org.mybatis.jpetstore.mapper")
public class MapperTestContext {

  /**
   * Data source.
   *
   * @return the data source
   */
  @Bean
  DataSource dataSource() {
    // Same image and init scripts as docker-compose.yaml; Testcontainers removes the container after the run.
    PostgreSQLContainer postgres = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));
    postgres.start();
    DriverManagerDataSource dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(),
        postgres.getPassword());
    ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
        new ClassPathResource("database/01-jpetstore-schema.sql"),
        new ClassPathResource("database/02-jpetstore-dataload.sql"),
        new ClassPathResource("database/03-quiz-dataload.sql"),
        new ClassPathResource("database/04-review-dataload.sql"),
        new ClassPathResource("database/05-chatbot-schema.sql"),
        new ClassPathResource("database/06-review-moderation-schema.sql"),
        new ClassPathResource("database/07-review-moderation-version.sql"),
        new ClassPathResource("database/08-review-ai-quiz-schema.sql"),
        new ClassPathResource("database/09-review-ai-quiz-handoff.sql"),
        new ClassPathResource("database/10-admin-operations.sql"),
        new ClassPathResource("database/11-admin-catalog.sql"),
        new ClassPathResource("database/12-admin-flow-consistency.sql"),
        new ClassPathResource("database/13-admin-assistant-demo-stock.sql"));
    populator.setSqlScriptEncoding("UTF-8");
    populator.execute(dataSource);
    return dataSource;
  }

  /**
   * Transaction manager.
   *
   * @return the platform transaction manager
   */
  @Bean
  PlatformTransactionManager transactionManager() {
    return new DataSourceTransactionManager(dataSource());
  }

  /**
   * Sql session factory.
   *
   * @return the sql session factory bean
   */
  @Bean
  SqlSessionFactoryBean sqlSessionFactory() {
    SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
    factoryBean.setDataSource(dataSource());
    factoryBean.setTypeAliasesPackage("org.mybatis.jpetstore.domain");
    return factoryBean;
  }

  /**
   * Jdbc template.
   *
   * @return the jdbc template
   */
  @Bean
  JdbcTemplate jdbcTemplate() {
    return new JdbcTemplate(dataSource());
  }

}
