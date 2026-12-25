package com.authserver.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Các trang web được phép gọi API từ trình duyệt (threat model 3.3). */
@ConfigurationProperties("app.cors")
record CorsProperties(@DefaultValue List<String> allowedOrigins) {}
