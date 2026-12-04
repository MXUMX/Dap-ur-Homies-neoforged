package com.cooptest.platform;

public final class WorldRenderEvents {
   public static final Event<WorldRenderEvents.Listener> START = new Event<>();
   public static final Event<WorldRenderEvents.Listener> BEFORE_ENTITIES = new Event<>();
   public static final Event<WorldRenderEvents.Listener> AFTER_TRANSLUCENT = new Event<>();
   public static final Event<WorldRenderEvents.Listener> LAST = new Event<>();

   private WorldRenderEvents() {
   }

   @FunctionalInterface
   public interface Listener {
      void onRender(WorldRenderContext var1);
   }
}
