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

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DotEnvFileTest {

  @TempDir
  Path dir;

  @Test
  void readsValue() throws Exception {
    Path env = dir.resolve(".env");
    Files.writeString(env, "# comment\nOTHER=1\nexport VOYAGE_API_KEY=\"pa-test\"\n");
    assertThat(DotEnvFile.read(env.toString(), "VOYAGE_API_KEY")).isEqualTo("pa-test");
    Files.writeString(env, "VOYAGE_API_KEY = pa-plain \n");
    assertThat(DotEnvFile.read(env.toString(), "VOYAGE_API_KEY")).isEqualTo("pa-plain");
  }

  @Test
  void missingGivesNull() throws Exception {
    Path env = dir.resolve(".env");
    Files.writeString(env, "VOYAGE_API_KEY=\n");
    assertThat(DotEnvFile.read(env.toString(), "VOYAGE_API_KEY")).isNull();
    assertThat(DotEnvFile.read(dir.resolve("nope").toString(), "VOYAGE_API_KEY")).isNull();
    assertThat(DotEnvFile.read(null, "VOYAGE_API_KEY")).isNull();
  }

}
