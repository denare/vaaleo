package tz.vaaleo;

import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class Gateway {
 public static void main(String[] args) { SpringApplication.run(Gateway.class, args); }

 record Session(String token, String installation, String secret) {}
 record Match(int kind) {}
 record TagResult(
  int kind, String name, String subcategory, String color, String secondaryColors,
  int pattern, String material, int warmth, int dress, String style, int coverage,
  String weatherFit, String occasions) {}
 record AssistantArgs(
  int kind, int occasion, int dress, String anchorId, List<String> excludeIds,
  String excludeColor, String color, String query) {}
 record AssistantResponse(String tool, AssistantArgs args, String reply) {}
 record Weather(
  double temp, long time, double minTemp, double maxTemp,
  int humidity, double windKmh, int rainProb, String city) {}
 record Grant(String installation, String ip, Instant expiry) {}

 private final Map<String, Grant> grants = new HashMap<>();
 private final Map<String, Weather> cache = new HashMap<>();
 private final Semaphore slots = new Semaphore(3);
 private final Providers providers;
 private final ObjectMapper json;
 private final QuotaStore quota;
 private final boolean trustProxyHeaders;

 @Autowired
 Gateway(
  Providers providers,
  ObjectMapper json,
  QuotaStore quota,
  @Value("${TRUST_PROXY_HEADERS:false}") boolean trustProxyHeaders) {
  this.providers = providers;
  this.json = json;
  this.quota = quota;
  this.trustProxyHeaders = trustProxyHeaders;
 }

 Gateway(Providers providers, ObjectMapper json, QuotaStore quota) {
  this(providers, json, quota, false);
 }

 Gateway(Providers providers, ObjectMapper json) {
  this(providers, json, new QuotaStore(json, null), false);
 }

 Gateway(Providers providers) {
  this(providers, new ObjectMapper());
 }

 @GetMapping("/health")
 Map<String, Object> health() {
  return Map.of(
   "status", "up",
   "ai", providers.activeProvider(),
   "weather", providers.weatherEnabled(),
   "durableQuota", quota.isDurable());
 }

 static class Denied extends RuntimeException {
  final int status;
  Denied(int status) { this.status = status; }
 }

 @ExceptionHandler(Exception.class)
 ResponseEntity<?> failure(Exception e) {
  int status = e instanceof Denied d ? d.status : 502;
  String trace = UUID.randomUUID().toString();
  org.slf4j.LoggerFactory.getLogger(Gateway.class).warn("trace={} status={}", trace, status);
  return ResponseEntity.status(status).body(Map.of("error", status, "trace", trace));
 }

 String clientIp(HttpServletRequest req) {
  if (trustProxyHeaders) {
   String xff = req.getHeader("X-Forwarded-For");
   if (xff != null && !xff.isBlank()) {
    String first = xff.split(",")[0].trim();
    if (!first.isEmpty() && first.length() <= 64) return first;
   }
  }
  return req.getRemoteAddr();
 }

 synchronized void check(String ip) {
  quota.checkIp(ip, false);
 }

 @PostMapping(value = "/session", consumes = "text/plain")
 synchronized Session enroll(HttpServletRequest req) {
  String ip = clientIp(req);
  if (!providers.enabled()) throw new Denied(503);
  grants.values().removeIf(g -> !g.expiry.isAfter(Instant.now()));
  if (grants.size() >= 500) throw new Denied(429);
  var enrolled = quota.enroll(ip, req.getHeader("X-Installation"), req.getHeader("X-Installation-Key"));
  String token = UUID.randomUUID().toString();
  grants.put("Bearer " + token, new Grant(enrolled.installation(), ip, Instant.now().plusSeconds(90)));
  return new Session(token, enrolled.installation(), enrolled.secret());
 }

 synchronized void consume(HttpServletRequest req) {
  String ip = clientIp(req);
  Grant grant = grants.remove(req.getHeader("Authorization"));
  if (grant == null || !grant.expiry.isAfter(Instant.now())) {
   quota.checkIp(ip, false);
   throw new Denied(401);
  }
  String inst = req.getHeader("X-Installation");
  boolean sameIp = grant.ip.equals(ip);
  boolean sameInstall = inst != null && inst.trim().equals(grant.installation);
  if (!sameIp && !sameInstall) {
   quota.checkIp(ip, false);
   throw new Denied(401);
  }
  quota.checkIp(ip, true);
 }

 synchronized void reserve() {
  quota.reserve(providers.cap);
 }

 static String read(HttpServletRequest req, int max) throws Exception {
  byte[] data = req.getInputStream().readNBytes(max + 1);
  if (data.length > max) throw new Denied(413);
  String input = new String(data, StandardCharsets.UTF_8).strip();
  if (input.isEmpty()) throw new Denied(400);
  return input;
 }

 @PostMapping(value = "/intent", consumes = "text/plain")
 Match match(HttpServletRequest req) throws Exception {
  consume(req);
  if (!slots.tryAcquire()) throw new Denied(429);
  try {
   String data = read(req, 500);
   reserve();
   return new Match(providers.match(data, false));
  } finally { slots.release(); }
 }

 @PostMapping(value = "/tag", consumes = "text/plain")
 TagResult tag(HttpServletRequest req) throws Exception {
  consume(req);
  if (!slots.tryAcquire()) throw new Denied(429);
  try {
   String data = read(req, 1600000);
   Providers.validate(data);
   reserve();
   return providers.tagGarment(data);
  } finally { slots.release(); }
 }

 @PostMapping(value = "/assistant", consumes = {"application/json", "text/plain"})
 AssistantResponse assistant(HttpServletRequest req) throws Exception {
  consume(req);
  if (!slots.tryAcquire()) throw new Denied(429);
  try {
   String raw = read(req, 12000);
   JsonNode payload;
   try { payload = json.readTree(raw); } catch (Exception e) { throw new Denied(400); }
   if (!payload.isObject() || Providers.cleanText(payload.path("message").asText(""), 300).isEmpty()) throw new Denied(400);
   reserve();
   return providers.assist(payload);
  } finally { slots.release(); }
 }

 @PostMapping(value = "/weather", consumes = "text/plain")
 Weather forecast(HttpServletRequest req) throws Exception {
  check(clientIp(req));
  String city = read(req, 60).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
  synchronized (cache) {
   var old = cache.get(city);
   if (old != null && System.currentTimeMillis() - old.time < 3600000) return old;
  }
  if (!slots.tryAcquire()) throw new Denied(429);
  try {
   var result = providers.weather(city);
   synchronized (cache) {
    if (cache.size() >= 200) cache.clear();
    cache.put(city, result);
   }
   return result;
  } finally { slots.release(); }
 }
}
