package com.authserver.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Gọi API qua HTTP thật, đi qua toàn bộ filter như client bên ngoài. */
public class ApiClient {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  private final String baseUrl;

  ApiClient(int port) {
    this.baseUrl = "http://localhost:" + port;
  }

  /** Phản hồi đã đọc xong. */
  public record Response(HttpResponse<String> raw) {

    public int status() {
      return raw.statusCode();
    }

    public JsonNode json() {
      return JSON.readTree(raw.body());
    }

    public String code() {
      return json().path("code").asString();
    }

    public String header(String name) {
      return raw.headers().firstValue(name).orElse(null);
    }
  }

  public Response get(String path, String... headers) {
    return send("GET", path, null, headers);
  }

  public Response post(String path, Object body, String... headers) {
    return send("POST", path, body, headers);
  }

  /**
   * @param body {@code null} là không có body; chuỗi được gửi nguyên văn; còn lại đổi thành JSON
   * @param headers các cặp tên, giá trị
   */
  public Response send(String method, String path, Object body, String... headers) {
    var request = HttpRequest.newBuilder(URI.create(baseUrl + path));
    if (body == null) {
      request.method(method, BodyPublishers.noBody());
    } else {
      var json = body instanceof String text ? text : JSON.writeValueAsString(body);
      request
          .header("Content-Type", "application/json")
          .method(method, BodyPublishers.ofString(json));
    }
    if (headers.length > 0) {
      request.headers(headers);
    }
    try {
      return new Response(HTTP.send(request.build(), BodyHandlers.ofString()));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  public Response register(String email, String password) {
    return post("/api/v1/auth/register", Map.of("email", email, "password", password));
  }
}
