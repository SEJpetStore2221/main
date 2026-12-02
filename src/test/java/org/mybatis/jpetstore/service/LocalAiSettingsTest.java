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

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class LocalAiSettingsTest {
  @Test
  void sharedLocalSettingsConfigureLatestDevWriterWithoutAnApiCall() throws Exception {
    String original = System.getProperty("jpetstore.envFile");
    Path file = Files.createTempFile("jpetstore-test-local-settings-", ".env");
    Files.writeString(file, "ANTHROPIC_API_KEY=sk-ant-test-only-not-a-real-key\n");
    System.setProperty("jpetstore.envFile", file.toString());
    String xml = Files.readString(Path.of("src/main/webapp/WEB-INF/applicationContext.xml")).replace(
        "<context:component-scan base-package=\"org.mybatis.jpetstore.service\" />", "<context:annotation-config />");
    // Avoid scanning test-only @Configuration classes from the service test package.
    assertThat(xml).doesNotContain("<context:component-scan");
    try (
        org.springframework.context.support.GenericApplicationContext context = new org.springframework.context.support.GenericApplicationContext()) {
      context.registerBean("productMapper", org.mybatis.jpetstore.mapper.ProductMapper.class,
          () -> org.mockito.Mockito.mock(org.mybatis.jpetstore.mapper.ProductMapper.class));
      context.registerBean("reviewQuizWriter", ReviewQuizWriter.class);
      new org.springframework.beans.factory.xml.XmlBeanDefinitionReader(context).loadBeanDefinitions(
          new org.springframework.core.io.ByteArrayResource(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      context.refresh();
      assertThat(context.getBean(ReviewQuizWriter.class).isAvailable()).isTrue();
    } finally {
      if (original == null)
        System.clearProperty("jpetstore.envFile");
      else
        System.setProperty("jpetstore.envFile", original);
      Files.deleteIfExists(file);
    }
  }
}
