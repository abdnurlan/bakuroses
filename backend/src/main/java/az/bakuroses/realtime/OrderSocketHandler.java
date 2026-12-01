package az.bakuroses.realtime;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OrderSocketHandler extends TextWebSocketHandler {
  private static final Logger log = LoggerFactory.getLogger(OrderSocketHandler.class);

  static final long PING_INTERVAL_MS = 25_000;
  static final long PING_TIMEOUT_MS = 20_000;

  private final JsonMapper json;
  private final Map<String, Client> clients = new ConcurrentHashMap<>();
  private final Map<String, Set<String>> rooms = new ConcurrentHashMap<>();
  private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
    Thread t = new Thread(r, "socket-heartbeat");
    t.setDaemon(true);
    return t;
  });

  private static final class Client {
    final WebSocketSession session;
    final Set<String> rooms = ConcurrentHashMap.newKeySet();
    volatile long lastPong = System.currentTimeMillis();
    volatile long lastPing;

    Client(WebSocketSession session) {
      this.session = session;
    }
  }

  public OrderSocketHandler(JsonMapper json) {
    this.json = json;
    heartbeat.scheduleAtFixedRate(this::pingAll, PING_INTERVAL_MS, PING_INTERVAL_MS, TimeUnit.MILLISECONDS);
  }

  @PreDestroy
  void stop() {
    heartbeat.shutdownNow();
  }

  @Override
  public void afterConnectionEstablished(WebSocketSession raw) throws Exception {
    WebSocketSession session = new ConcurrentWebSocketSessionDecorator(raw, 10_000, 512 * 1024);
    Client client = new Client(session);
    clients.put(raw.getId(), client);

    String sid = UUID.randomUUID().toString().replace("-", "");
    send(client, "0{\"sid\":\"" + sid + "\",\"upgrades\":[],\"pingInterval\":" + PING_INTERVAL_MS
        + ",\"pingTimeout\":" + PING_TIMEOUT_MS + ",\"maxPayload\":1000000}");
  }

  @Override
  protected void handleTextMessage(WebSocketSession raw, TextMessage message) {
    Client client = clients.get(raw.getId());
    if (client == null) return;
    String packet = message.getPayload();
    if (packet.isEmpty()) return;

    switch (packet.charAt(0)) {
      case '3' -> client.lastPong = System.currentTimeMillis();
      case '2' -> send(client, "3" + packet.substring(1));
      case '1' -> close(client);
      case '4' -> handleSocketIo(client, packet.substring(1));
      default -> {
      }
    }
  }

  private void handleSocketIo(Client client, String packet) {
    if (packet.isEmpty()) return;
    char type = packet.charAt(0);
    String rest = packet.substring(1);

    if (type == '0') {
      if (rest.startsWith("/")) {
        int comma = rest.indexOf(',');
        String namespace = comma >= 0 ? rest.substring(0, comma) : rest;
        if (!namespace.equals("/")) {
          send(client, "44" + namespace + ",{\"message\":\"Invalid namespace\"}");
          return;
        }
      }
      send(client, "40{\"sid\":\"" + UUID.randomUUID().toString().replace("-", "") + "\"}");
    } else if (type == '1') {
      leaveAll(client);
    } else if (type == '2') {
      handleEvent(client, rest);
    }
  }

  private void handleEvent(Client client, String rest) {
    int i = 0;
    while (i < rest.length() && Character.isDigit(rest.charAt(i))) i++;
    try {
      JsonNode args = json.readTree(rest.substring(i));
      if (!args.isArray() || args.isEmpty()) return;
      if ("track-order".equals(args.get(0).asString()) && args.size() > 1) {
        JsonNode orderId = args.get(1);
        if (orderId.isString() || orderId.isNumber()) join(client, "order:" + orderId.asString());
      }
    } catch (Exception e) {
      log.debug("Ignoring malformed socket packet: {}", e.getMessage());
    }
  }

  private void join(Client client, String room) {
    client.rooms.add(room);
    rooms.computeIfAbsent(room, k -> ConcurrentHashMap.newKeySet()).add(client.session.getId());
  }

  private void leaveAll(Client client) {
    for (String room : client.rooms) {
      Set<String> members = rooms.get(room);
      if (members != null) {
        members.remove(client.session.getId());
        if (members.isEmpty()) rooms.remove(room, members);
      }
    }
    client.rooms.clear();
  }

  public void emit(String room, String event, Object payload) {
    Set<String> members = rooms.get(room);
    if (members == null || members.isEmpty()) return;
    String packet = "42" + json.writeValueAsString(new Object[] {event, payload});
    for (String id : members) {
      Client client = clients.get(id);
      if (client != null) send(client, packet);
    }
  }

  @Override
  public void afterConnectionClosed(WebSocketSession raw, CloseStatus status) {
    Client client = clients.remove(raw.getId());
    if (client != null) leaveAll(client);
  }

  @Override
  public void handleTransportError(WebSocketSession raw, Throwable exception) {
    Client client = clients.get(raw.getId());
    if (client != null) close(client);
  }

  private void pingAll() {
    long now = System.currentTimeMillis();
    for (Client client : clients.values()) {
      if (client.lastPing > 0 && client.lastPong < client.lastPing && now - client.lastPing > PING_TIMEOUT_MS) {
        close(client);
        continue;
      }
      client.lastPing = now;
      send(client, "2");
    }
  }

  private void send(Client client, String packet) {
    try {
      if (client.session.isOpen()) client.session.sendMessage(new TextMessage(packet));
    } catch (IOException | IllegalStateException e) {
      close(client);
    }
  }

  private void close(Client client) {
    clients.remove(client.session.getId());
    leaveAll(client);
    try {
      client.session.close();
    } catch (IOException ignored) {
    }
  }
}
