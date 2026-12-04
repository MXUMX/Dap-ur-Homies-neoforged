package com.cooptest;

import com.cooptest.platform.ServerTickEvents;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class DapSessionManager {
   private static final Map<UUID, DapSession> activeSessions = new HashMap<>();
   private static final Set<UUID> playersInSession = new HashSet<>();

   public static void register() {
      ServerTickEvents.END_SERVER_TICK.register(DapSessionManager::tick);
   }

   public static DapSession createSession(UUID playerA, UUID playerB, double targetDistance, DapSession.DapType type) {
      if (playerA == null || playerB == null || playerA.equals(playerB) || type == null
            || !Double.isFinite(targetDistance) || targetDistance <= 0) return null;
      if (isInSession(playerA)) {
         return null;
      }

      if (isInSession(playerB)) {
         return null;
      }

      DapSession session = new DapSession(playerA, playerB, targetDistance, type);
      activeSessions.put(playerA, session);
      playersInSession.add(playerA);
      playersInSession.add(playerB);
      return session;
   }

   public static DapSession createSession(ServerPlayer first, ServerPlayer second, double targetDistance, DapSession.DapType type) {
      if (first == null || second == null) return null;
      var session = createSession(first.getUUID(), second.getUUID(), targetDistance, type);
      if (session != null) session.bindParticipants(first, second);
      return session;
   }

   public static DapSession getSession(UUID playerId) {
      DapSession session = activeSessions.get(playerId);
      if (session != null) {
         return session;
      }

      for (DapSession s : activeSessions.values()) {
         if (s.getPlayerBId().equals(playerId)) {
            return s;
         }
      }

      return null;
   }

   public static boolean isInSession(UUID playerId) {
      return playersInSession.contains(playerId);
   }

   public static void removeSession(UUID playerA) {
      DapSession session = activeSessions.remove(playerA);
      if (session != null) {
         session.cancel();
         playersInSession.remove(session.getPlayerAId());
         playersInSession.remove(session.getPlayerBId());
      }
   }

   public static void removeSessionForPlayer(UUID playerId) {
      DapSession session = getSession(playerId);
      if (session != null) {
         removeSession(session.getPlayerAId());
      }
   }

   private static void tick(MinecraftServer server) {
      for (DapSession session : new ArrayList<>(activeSessions.values())) {
         if (activeSessions.get(session.getPlayerAId()) != session) continue;
         session.tick(server);
         if (session.isPositioningComplete() || session.isCancelled() || session.getTickCount() > 100) {
            UUID playerA = session.getPlayerAId();
            UUID playerB = session.getPlayerBId();
            if (activeSessions.remove(playerA, session)) {
               playersInSession.remove(playerA);
               playersInSession.remove(playerB);
            }
         }
      }
   }

   public static Collection<DapSession> getAllSessions() {
      return activeSessions.values();
   }

   public static void clearAll() {
      for (var session : activeSessions.values()) session.cancel();
      DapImpactTimeline.clear();
      activeSessions.clear();
      playersInSession.clear();
   }
}
