package com.example.clothingshop.service.auth;

import static com.example.clothingshop.repository.admin.AdminRepository.number;

import com.example.clothingshop.common.BusinessException;
import com.example.clothingshop.integration.auth.RecoveryDelivery;
import com.example.clothingshop.repository.admin.AdminRepository;
import com.example.clothingshop.repository.auth.AuthOperationsRepository;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.*;
import org.springframework.core.env.Environment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

@Service
public class PasswordRecoveryService {
  private final AuthOperationsRepository queries;
  private final AdminRepository db;
  private final PasswordEncoder encoder;
  private final RecoveryDelivery delivery;
  private final String base;
  private final ConcurrentHashMap<String, long[]> attempts = new ConcurrentHashMap<>();
  private final SecureRandom random = new SecureRandom();
  private final Environment environment;
  private final String configuredResetKey;

  public PasswordRecoveryService(
      AdminRepository db,
      PasswordEncoder encoder,
      RecoveryDelivery delivery,
      @Value("${shop.reset.base-url:http://localhost:8888}") String base,
      AuthOperationsRepository queries,
      Environment environment,
      @Value("${shop.admin-reset.key:}") String configuredResetKey) {
    this.queries = queries;
    this.db = db;
    this.encoder = encoder;
    this.delivery = delivery;
    this.base = base;
    this.environment = environment;
    this.configuredResetKey = configuredResetKey;
  }

  @Transactional
  public void emergencyReset(String identifier, String suppliedKey, String ip) {
    long now = System.currentTimeMillis();
    long[] attempt =
        attempts.compute(
            "emergency:" + ip,
            (k, v) ->
                v == null || v[1] < now
                    ? new long[] {1, now + 600000}
                    : new long[] {v[0] + 1, v[1]});
    if (attempt[0] > 5)
      throw new BusinessException("Bạn thử key khẩn cấp quá nhiều lần. Vui lòng thử lại sau 10 phút.");

    String configured = resolveResetKey();
    if (configured.isBlank())
      throw new BusinessException("Chức năng đặt lại khẩn cấp chưa được cấu hình.");
    if (!MessageDigest.isEqual(
        configured.getBytes(StandardCharsets.UTF_8),
        suppliedKey.strip().getBytes(StandardCharsets.UTF_8)))
      throw new BusinessException("Key khẩn cấp không đúng.");

    var found = queries.listAdmin("u", identifier.strip());
    if (found.isEmpty())
      throw new BusinessException("Không tìm thấy tài khoản quản trị đang hoạt động.");
    long manager = number(found.get(0), "ID");
    queries.updateManagerPasswordReset("i", manager);
    queries.updateManager("p", encoder.encode("abc12345678910"), "i", manager);
    db.audit(manager, "ADMIN_PASSWORD_EMERGENCY_RESET", "MANAGER", manager);
  }

  private String resolveResetKey() {
    String envKey = environment.getProperty("ADMIN_RESET_KEY");
    if (envKey != null && !envKey.isBlank()) return envKey.strip();
    if (!configuredResetKey.isBlank()) return configuredResetKey.strip();

    Path current = Path.of("").toAbsolutePath();
    List<Path> candidates = List.of(
        current.resolve(".env"),
        current.resolve("../.env"),
        current.resolve("../../.env"),
        current.resolve("admin/.env"),
        current.resolve("../admin/.env"));
    for (Path path : candidates) {
      try {
        if (!Files.isRegularFile(path)) continue;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
          String trimmed = line.strip();
          if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.startsWith("ADMIN_RESET_KEY="))
            continue;
          String value = trimmed.substring("ADMIN_RESET_KEY=".length()).strip();
          if (value.length() >= 2
              && ((value.startsWith("\"") && value.endsWith("\""))
                  || (value.startsWith("'") && value.endsWith("'"))))
            value = value.substring(1, value.length() - 1);
          if (!value.isBlank()) return value.strip();
        }
      } catch (Exception ignored) {
      }
    }
    return "";
  }

  @Transactional
  public boolean request(String identifier, String ip) {
    long now = System.currentTimeMillis();
    if (attempts.size() > 10000) attempts.entrySet().removeIf(e -> e.getValue()[1] < now);
    if (attempts.size() > 10000 && !attempts.containsKey(ip)) return false;
    long[] attempt =
        attempts.compute(
            ip,
            (k, v) ->
                v == null || v[1] < now
                    ? new long[] {1, now + 600000}
                    : new long[] {v[0] + 1, v[1]});
    if (attempt[0] > 5) return false;
    var found = queries.listManager("u", identifier.strip());
    if (found.isEmpty()) return true;
    var manager = found.get(0);
    long id = number(manager, "ID");
    var locked = queries.findManager("i", id);
    if (number(locked, "STATUS") != 1) return true;
    queries.updateManagerPasswordReset("i", id);
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    queries.insertManagerPasswordReset(
        "i", id, "t", hash(token), "v", number(locked, "AUTH_VERSION"));
    db.audit(id, "PASSWORD_RESET_REQUEST", "MANAGER", id);
    String url = base.replaceAll("/+$", "") + "/reset-password#token=" + token,
        email = manager.get("EMAIL").toString();
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            try {
              delivery.deliver(email, url);
            } catch (Exception e) {
              org.slf4j.LoggerFactory.getLogger(PasswordRecoveryService.class)
                  .warn("Không gửi được thư khôi phục; kiểm tra cấu hình gửi thư trên máy chủ.");
            }
          }
        });
    return true;
  }

  @Transactional
  public void reset(String token, String password) {
    if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
      throw new BusinessException("Mật khẩu cần ít nhất 12 ký tự và tối đa 72 byte UTF-8");
    var found = queries.listManagerPasswordReset("t", hash(token));
    if (found.isEmpty()) throw new BusinessException("Liên kết không hợp lệ, đã dùng hoặc hết hạn");
    long manager = number(found.get(0), "MANAGER_ID");
    var account = queries.findManager2("i", manager);
    var valid = queries.listManagerPasswordReset2("t", hash(token));
    if (valid.isEmpty()
        || number(account, "STATUS") != 1
        || number(account, "DELETE_FLAG") != 0
        || number(account, "AUTH_VERSION") != number(valid.get(0), "AUTH_VERSION"))
      throw new BusinessException("Liên kết không hợp lệ, đã dùng hoặc hết hạn");
    queries.updateManager("p", encoder.encode(password), "i", manager);
    queries.updateManagerPasswordReset("i", manager);
    db.audit(manager, "PASSWORD_RESET", "MANAGER", manager);
  }

  private String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
