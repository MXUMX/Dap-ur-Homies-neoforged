package com.cooptest.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Event<T> {
   private final List<T> listeners = new CopyOnWriteArrayList<>();

   public void register(T listener) {
      this.listeners.add(listener);
   }

   public List<T> listeners() {
      return this.listeners;
   }
}
