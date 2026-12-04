package com.cooptest.platform;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.cooptest.platform.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PlatformNeoForge {
   private static final String NET_VERSION = "4";

   public static void init(IEventBus modBus) {
      modBus.addListener(PlatformNeoForge::onRegisterPayloads);
      modBus.addListener(PlatformNeoForge::onBuildCreativeTab);
      IEventBus game = NeoForge.EVENT_BUS;
      game.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> {
         for (ServerTickEvents.StartTick l : ServerTickEvents.START_SERVER_TICK.listeners()) {
            l.onStartTick(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
         for (ServerTickEvents.EndTick l : ServerTickEvents.END_SERVER_TICK.listeners()) {
            l.onEndTick(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.server.ServerStartingEvent e) -> {
         for (ServerLifecycleEvents.ServerStarting l : ServerLifecycleEvents.SERVER_STARTING.listeners()) {
            l.onServerStarting(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> {
         for (ServerLifecycleEvents.ServerStarted l : ServerLifecycleEvents.SERVER_STARTED.listeners()) {
            l.onServerStarted(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.server.ServerStoppingEvent e) -> {
         for (ServerLifecycleEvents.ServerStopping l : ServerLifecycleEvents.SERVER_STOPPING.listeners()) {
            l.onServerStopping(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
         for (ServerLifecycleEvents.ServerStopped l : ServerLifecycleEvents.SERVER_STOPPED.listeners()) {
            l.onServerStopped(e.getServer());
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
         if (e.getEntity() instanceof ServerPlayer p) {
            PacketSender var5 = payload -> ServerPlayNetworking.send(p, payload);

            for (ServerPlayConnectionEvents.Join l : ServerPlayConnectionEvents.JOIN.listeners()) {
               l.onPlayReady(p.connection, var5, p.level().getServer());
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
         if (e.getEntity() instanceof ServerPlayer p) {
            for (ServerPlayConnectionEvents.Disconnect l : ServerPlayConnectionEvents.DISCONNECT.listeners()) {
               l.onPlayDisconnect(p.connection, p.level().getServer());
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> {
         if (e.getEntity() instanceof ServerPlayer p) {
            MinecraftServer s = p.level().getServer();
            if (s != null) {
               ServerLevel from = s.getLevel(e.getFrom());
               ServerLevel to = s.getLevel(e.getTo());

               for (ServerEntityWorldChangeEvents.AfterPlayerChange l : ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.listeners()) {
                  l.afterChangeWorld(p, from, to);
               }
            }
         }
      });
      game.addListener(EventPriority.HIGH, (net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> {
         if (!e.getEntity().level().isClientSide()) {
            for (ServerLivingEntityEvents.AllowDamage l : ServerLivingEntityEvents.ALLOW_DAMAGE.listeners()) {
               if (!l.allowDamage(e.getEntity(), e.getSource(), e.getAmount())) {
                  e.setCanceled(true);
                  return;
               }
            }
         }
      });
      game.addListener(EventPriority.HIGH, (net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
         if (!e.getEntity().level().isClientSide()) {
            for (ServerLivingEntityEvents.AllowDeath l : ServerLivingEntityEvents.ALLOW_DEATH.listeners()) {
               if (!l.allowDeath(e.getEntity(), e.getSource(), 0.0F)) {
                  e.setCanceled(true);
                  return;
               }
            }
         }
      });
      game.addListener(EventPriority.LOWEST, (net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
         if (!e.isCanceled() && !e.getEntity().level().isClientSide()) {
            for (ServerLivingEntityEvents.AfterDeath l : ServerLivingEntityEvents.AFTER_DEATH.listeners()) {
               l.afterDeath(e.getEntity(), e.getSource());
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) -> {
         for (UseEntityCallback l : UseEntityCallback.EVENT.listeners()) {
            InteractionResult r = l.interact(e.getEntity(), e.getLevel(), e.getHand(), e.getTarget(), null);
            if (r != InteractionResult.PASS) {
               e.setCancellationResult(r);
               e.setCanceled(true);
               return;
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) -> {
         Player p = e.getEntity();

         for (AttackEntityCallback l : AttackEntityCallback.EVENT.listeners()) {
            InteractionResult r = l.interact(p, p.level(), InteractionHand.MAIN_HAND, e.getTarget(), null);
            if (r != InteractionResult.PASS) {
               e.setCanceled(true);
               return;
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) -> {
         for (UseItemCallback l : UseItemCallback.EVENT.listeners()) {
            InteractionResultHolder<ItemStack> r = l.interact(e.getEntity(), e.getLevel(), e.getHand());
            if (r.getResult() != InteractionResult.PASS) {
               e.setCancellationResult(r.getResult());
               e.setCanceled(true);
               return;
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
         for (UseBlockCallback l : UseBlockCallback.EVENT.listeners()) {
            InteractionResult r = l.interact(e.getEntity(), e.getLevel(), e.getHand(), e.getHitVec());
            if (r != InteractionResult.PASS) {
               e.setCancellationResult(r);
               e.setCanceled(true);
               return;
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) -> {
         if (e.getAction() == Action.START) {
            for (AttackBlockCallback l : AttackBlockCallback.EVENT.listeners()) {
               InteractionResult r = l.interact(e.getEntity(), e.getLevel(), e.getHand(), e.getPos(), e.getFace());
               if (r != InteractionResult.PASS) {
                  e.setCanceled(true);
                  return;
               }
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.level.block.BreakBlockEvent e) -> {
         if (e.getLevel() instanceof Level w) {
            for (PlayerBlockBreakEvents.Before l : PlayerBlockBreakEvents.BEFORE.listeners()) {
               if (!l.beforeBlockBreak(w, e.getPlayer(), e.getPos(), e.getState(), w.getBlockEntity(e.getPos()))) {
                  e.setCanceled(true);
                  return;
               }
            }
         }
      });
      game.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) -> {
         for (CommandRegistrationCallback l : CommandRegistrationCallback.EVENT.listeners()) {
            l.register(e.getDispatcher(), e.getBuildContext(), e.getCommandSelection());
         }
      });
   }

   private static void onRegisterPayloads(RegisterPayloadHandlersEvent e) {
      PayloadRegistrar r = e.registrar(NET_VERSION);
      Set<Identifier> c2sIds = new HashSet<>();

      for (PayloadTypeRegistry.Entry en : PayloadTypeRegistry.c2s()) {
         c2sIds.add(en.id().id());
      }

      Set<Identifier> both = new HashSet<>();

      for (PayloadTypeRegistry.Entry en : PayloadTypeRegistry.s2c()) {
         Type id = en.id();
         StreamCodec codec = en.codec();
         if (c2sIds.contains(id.id())) {
            both.add(id.id());
            r.playBidirectional(id, codec, PlatformNeoForge::serverDispatch, PlatformNeoForge::clientDispatch);
         } else {
            r.playToClient(id, codec, (payload, ctx) -> clientDispatch(payload, ctx));
         }
      }

      for (PayloadTypeRegistry.Entry en : PayloadTypeRegistry.c2s()) {
         if (!both.contains(en.id().id())) {
            Type id = en.id();
            StreamCodec codec = en.codec();
            r.playToServer(id, codec, (payload, ctx) -> serverDispatch(payload, ctx));
         }
      }
   }

   private static void route(CustomPacketPayload payload, IPayloadContext ctx) {
      if (ctx.flow().isClientbound()) {
         clientDispatch(payload, ctx);
      } else {
         serverDispatch(payload, ctx);
      }
   }

   private static void serverDispatch(CustomPacketPayload payload, IPayloadContext ctx) {
      if (ctx.player() instanceof ServerPlayer sp) {
         ServerPlayNetworking.dispatch(payload, sp);
      }
   }

   private static void clientDispatch(CustomPacketPayload payload, IPayloadContext ctx) {
      PlatformNeoForgeClient.dispatch(payload);
   }

   private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent e) {
      Event<ItemGroupEvents.ModifyEntries> ev = ItemGroupEvents.EVENTS.get(e.getTabKey());
      if (ev != null) {
         ItemGroupEvents.Entries entries = stack -> {
            try {
               e.accept(stack);
            } catch (IllegalArgumentException var3) {
            }
         };

         for (ItemGroupEvents.ModifyEntries l : ev.listeners()) {
            l.modifyEntries(entries);
         }
      }
   }

   private PlatformNeoForge() {
   }
}
