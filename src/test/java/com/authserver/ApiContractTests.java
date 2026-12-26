package com.authserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.audit.AuditEventType;
import com.authserver.common.error.ErrorCode;
import com.authserver.support.IntegrationTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hợp đồng {@code docs/api/openapi.yaml} (viết tay, duyệt trước khi code) phải khớp với API thật mà
 * springdoc đọc từ controller. Sửa một bên mà quên bên kia thì test này đỏ.
 */
class ApiContractTests extends IntegrationTest {

  private static final Set<String> METHODS = Set.of("get", "post", "put", "delete", "patch");

  private static JsonNode contract() throws Exception {
    try (var yaml = Files.newBufferedReader(Path.of("docs/api/openapi.yaml"))) {
      return JsonMapper.shared().valueToTree(new Yaml().load(yaml));
    }
  }

  /** "POST /path" → "tham số | mã thành công | có body hay không". */
  private static Map<String, String> operations(JsonNode api) {
    var result = new TreeMap<String, String>();
    api.path("paths")
        .forEachEntry((path, item) ->
            item.forEachEntry((method, operation) -> {
              if (METHODS.contains(method)) {
                var parameters =
                    Stream.concat(
                            item.path("parameters").valueStream(),
                            operation.path("parameters").valueStream())
                        .map(parameter -> resolve(api, parameter))
                        .filter(
                            parameter -> Set.of("path", "query").contains(text(parameter, "in")))
                        .map(parameter -> text(parameter, "in") + ":" + text(parameter, "name"))
                        .sorted()
                        .toList();
                var success =
                    operation.path("responses").propertyNames().stream()
                        .filter(status -> status.startsWith("2"))
                        .sorted()
                        .toList();
                result.put(
                    method.toUpperCase() + " " + path,
                    parameters + " | " + success + " | body=" + operation.has("requestBody"));
              }
            }));
    return result;
  }

  private static JsonNode resolve(JsonNode api, JsonNode node) {
    return node.has("$ref") ? api.at(text(node, "$ref").substring(1)) : node;
  }

  private static String text(JsonNode node, String field) {
    return node.path(field).asString();
  }

  private static Set<String> names(Enum<?>[] values) {
    return Arrays.stream(values).map(Enum::name).collect(Collectors.toSet());
  }

  private static Set<String> values(JsonNode array) {
    return array.valueStream().map(JsonNode::asString).collect(Collectors.toSet());
  }

  @Test
  void endpointsMatchTheContract() throws Exception {
    var actual = operations(api.get("/v3/api-docs").json());

    assertThat(actual).isNotEmpty().containsExactlyInAnyOrderEntriesOf(operations(contract()));
  }

  @Test
  void enumsMatchTheContract() throws Exception {
    var schemas = contract().path("components").path("schemas");

    assertThat(values(schemas.at("/AuditEventType/enum")))
        .isEqualTo(names(AuditEventType.values()));
    assertThat(values(schemas.at("/Problem/properties/code/enum")))
        .isEqualTo(names(ErrorCode.values()));
  }

  @Test // US-19: Swagger có chỗ dán access token
  void swaggerOffersBearerAuthentication() {
    var docs = api.get("/v3/api-docs").json();

    assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asString())
        .isEqualTo("bearer");
    assertThat(docs.at("/security/0").has("bearerAuth")).isTrue();
  }
}
