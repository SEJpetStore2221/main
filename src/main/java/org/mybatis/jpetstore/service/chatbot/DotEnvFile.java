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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * .env 파일에서 값 하나를 읽는다 (KEY=VALUE 줄, # 주석, export 접두어, 따옴표 허용). 값은 로그에 남기지 않는다.
 */
final class DotEnvFile {

  /** .env 경로를 담는 시스템 속성 (pom 의 tomcat9 프로필이 넘김). */
  static final String PATH_PROPERTY = "jpetstore.envFile";

  private static final Logger log = LoggerFactory.getLogger(DotEnvFile.class);

  private DotEnvFile() {
  }

  /**
   * 설정값(환경변수/시스템 속성)이 있으면 그 값, 없으면 {@link #PATH_PROPERTY} 의 .env 파일에서 읽은 값.
   *
   * @param value
   *          스프링이 넘긴 설정값 (없으면 빈 문자열이나 null)
   * @param key
   *          .env 에서 찾을 키 (예: ANTHROPIC_API_KEY)
   *
   * @return 값, 어디에도 없으면 null
   */
  static String valueOrEnvFile(String value, String key) {
    return value != null && !value.isBlank() ? value : read(System.getProperty(PATH_PROPERTY), key);
  }

  /** 파일이나 키가 없으면 null. */
  static String read(String path, String key) {
    if (path == null || path.isBlank()) {
      return null;
    }
    Path file = Paths.get(path);
    if (!Files.isReadable(file)) {
      return null;
    }
    try {
      for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
        String trimmed = line.strip();
        if (trimmed.startsWith("export ")) {
          trimmed = trimmed.substring("export ".length()).strip();
        }
        int eq = trimmed.indexOf('=');
        if (trimmed.startsWith("#") || eq <= 0 || !trimmed.substring(0, eq).strip().equals(key)) {
          continue;
        }
        String value = trimmed.substring(eq + 1).strip();
        if (value.length() >= 2
            && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"))) {
          value = value.substring(1, value.length() - 1);
        }
        if (!value.isEmpty()) {
          log.info("{} loaded from {}", key, file);
          return value;
        }
      }
    } catch (IOException e) {
      log.warn("Could not read {}: {}", file, e.getMessage());
    }
    return null;
  }

}
