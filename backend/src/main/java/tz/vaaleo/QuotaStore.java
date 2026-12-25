package tz.vaaleo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class QuotaStore {
 static final int MAX_INSTALLATIONS = 10_000;
 static final int MAX_IPS = 5_000;
 static final long INSTALL_TTL_HOURS = 30L * 24L;

 record EnrollResult(String installation, String secret) {}

 static class InstallState {
  public String secretHash = "";
  public long lastSeenHour;
  public long hourWindow;
  public int hourCount;
  public long dayWindow;
  public int dayCount;
 }

 static class PersistedState {
  public long hourWindow;
  public int spent;
  public Map<String, InstallState> installs = new HashMap<>();
  public Map<String, Integer> ipUsage = new HashMap<>();
  public Map<String, Integer> ipUnauthUsage = new HashMap<>();
  public Map<String, Integer> ipEnrollUsage = new HashMap<>();
 }

 private final ObjectMapper json;
 private final Path statePath;
 private final int ipHourlyCap;
 private final int ipUnauthHourlyCap;
 private final int ipEnrollHourlyCap;
 private final int installHourlyCap;
 private final int installDailyCap;
 private final SecureRandom random = new SecureRandom();
 private PersistedState state = new PersistedState();

 @Autowired
 QuotaStore(
  ObjectMapper json,
  @Value("${QUOTA_STATE_PATH:}") String statePath,
  @Value("${IP_HOURLY_CAP:180}") int ipHourlyCap,
  @Value("${IP_UNAUTH_HOURLY_CAP:40}") int ipUnauthHourlyCap,
  @Value("${IP_ENROLL_HOURLY_CAP:12}") int ipEnrollHourlyCap,
  @Value("${INSTALL_HOURLY_CAP:8}") int installHourlyCap,
  @Value("${INSTALL_DAILY_CAP:24}") int installDailyCap) {
  this(
   json,
   statePath == null || statePath.isBlank() ? null : Path.of(statePath.trim()),
   ipHourlyCap,
   ipUnauthHourlyCap,
   ipEnrollHourlyCap,
   installHourlyCap,
   installDailyCap);
 }

 QuotaStore(ObjectMapper json, Path statePath) {
  this(json, statePath, 180, 40, 12, 8, 24);
 }

 QuotaStore(
  ObjectMapper json,
  Path statePath,
  int ipHourlyCap,
  int ipUnauthHourlyCap,
  int ipEnrollHourlyCap,
  int installHourlyCap,
  int installDailyCap) {
  this.json = json;
  this.statePath = statePath;
  this.ipHourlyCap = Math.max(1, ipHourlyCap);
  this.ipUnauthHourlyCap = Math.max(1, ipUnauthHourlyCap);
  this.ipEnrollHourlyCap = Math.max(1, ipEnrollHourlyCap);
  this.installHourlyCap = Math.max(1, installHourlyCap);
  this.installDailyCap = Math.max(1, installDailyCap);
  load();
 }

 boolean isDurable() {
  return statePath != null;
 }

 synchronized void checkIp(String ip, boolean authenticated) {
  rollWindow(Instant.now());
  if (state.ipUsage.size() >= MAX_IPS && !state.ipUsage.containsKey(ip)) {
   throw new Gateway.Denied(429);
  }
  int total = state.ipUsage.merge(ip, 1, Integer::sum);
  if (total > ipHourlyCap) {
   persist();
   throw new Gateway.Denied(429);
  }
  if (!authenticated) {
   int unauth = state.ipUnauthUsage.merge(ip, 1, Integer::sum);
   if (unauth > ipUnauthHourlyCap) {
    persist();
    throw new Gateway.Denied(429);
   }
  }
  persist();
 }

 synchronized EnrollResult enroll(String ip, String installationHeader, String keyHeader) {
  Instant now = Instant.now();
  rollWindow(now);
  long hour = now.getEpochSecond() / 3600;
  long day = now.getEpochSecond() / 86400;

  if (state.ipUsage.size() >= MAX_IPS && !state.ipUsage.containsKey(ip)) {
   throw new Gateway.Denied(429);
  }
  if (state.ipUsage.merge(ip, 1, Integer::sum) > ipHourlyCap) {
   persist();
   throw new Gateway.Denied(429);
  }

  String id = installationHeader == null ? "" : installationHeader.trim();
  InstallState existing = id.isEmpty() ? null : state.installs.get(id);
  if (existing != null) {
   if (keyHeader == null || keyHeader.isBlank() || !verifyKey(keyHeader.trim(), existing.secretHash)) {
    persist();
    throw new Gateway.Denied(401);
   }
   if (existing.hourWindow != hour) {
    existing.hourWindow = hour;
    existing.hourCount = 0;
   }
   if (existing.dayWindow != day) {
    existing.dayWindow = day;
    existing.dayCount = 0;
   }
   if (existing.hourCount >= installHourlyCap || existing.dayCount >= installDailyCap) {
    persist();
    throw new Gateway.Denied(429);
   }
   existing.hourCount++;
   existing.dayCount++;
   existing.lastSeenHour = hour;
   persist();
   return new EnrollResult(id, "");
  }

  if (state.installs.size() >= MAX_INSTALLATIONS
   || state.ipEnrollUsage.merge(ip, 1, Integer::sum) > ipEnrollHourlyCap) {
   persist();
   throw new Gateway.Denied(429);
  }

  String newId = UUID.randomUUID().toString();
  String secret = generateSecret();
  InstallState created = new InstallState();
  created.secretHash = sha256Base64(secret);
  created.lastSeenHour = hour;
  created.hourWindow = hour;
  created.hourCount = 1;
  created.dayWindow = day;
  created.dayCount = 1;
  state.installs.put(newId, created);
  persist();
  return new EnrollResult(newId, secret);
 }

 synchronized void reserve(int cap) {
  rollWindow(Instant.now());
  if (state.spent >= cap) {
   throw new Gateway.Denied(429);
  }
  state.spent++;
  persist();
 }

 synchronized int spent() {
  rollWindow(Instant.now());
  return state.spent;
 }

 private void rollWindow(Instant now) {
  long hour = now.getEpochSecond() / 3600;
  if (state.hourWindow != hour) {
   state.hourWindow = hour;
   state.spent = 0;
   state.ipUsage.clear();
   state.ipUnauthUsage.clear();
   state.ipEnrollUsage.clear();
   state.installs.values().removeIf(st -> hour - st.lastSeenHour >= INSTALL_TTL_HOURS);
  }
 }

 private String generateSecret() {
  byte[] bytes = new byte[32];
  random.nextBytes(bytes);
  return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
 }

 private static String sha256Base64(String value) {
  try {
   byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
   return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  } catch (Exception e) {
   throw new IllegalStateException(e);
  }
 }

 private static boolean verifyKey(String presentedKey, String expectedHash) {
  if (expectedHash == null || expectedHash.isEmpty()) return false;
  byte[] actual = sha256Base64(presentedKey).getBytes(StandardCharsets.UTF_8);
  byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
  return MessageDigest.isEqual(actual, expected);
 }

 private void load() {
  if (statePath == null || !Files.exists(statePath)) return;
  try {
   PersistedState loaded = json.readValue(statePath.toFile(), PersistedState.class);
   if (loaded != null) {
    if (loaded.installs == null) loaded.installs = new HashMap<>();
    if (loaded.ipUsage == null) loaded.ipUsage = new HashMap<>();
    if (loaded.ipUnauthUsage == null) loaded.ipUnauthUsage = new HashMap<>();
    if (loaded.ipEnrollUsage == null) loaded.ipEnrollUsage = new HashMap<>();
    this.state = loaded;
    rollWindow(Instant.now());
   }
  } catch (Exception e) {
   LoggerFactory.getLogger(QuotaStore.class).warn("quota_state_load_failed");
  }
 }

 private void persist() {
  if (statePath == null) return;
  try {
   Path parent = statePath.getParent();
   if (parent != null) Files.createDirectories(parent);
   Path tmp = statePath.resolveSibling(statePath.getFileName().toString() + ".tmp");
   json.writeValue(tmp.toFile(), state);
   try {
    Files.move(tmp, statePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
   } catch (AtomicMoveNotSupportedException e) {
    Files.move(tmp, statePath, StandardCopyOption.REPLACE_EXISTING);
   }
  } catch (IOException e) {
   LoggerFactory.getLogger(QuotaStore.class).warn("quota_state_persist_failed");
  }
 }
}
