package com.cooptest.client.compat;

import com.cooptest.client.CoopAnimationHandler;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.util.UUID;

final class EmfPauseCondition implements InvocationHandler {
    static final EmfPauseCondition INSTANCE = new EmfPauseCondition();

    @Override
    public Object invoke(Object proxy, Method method, Object[] arguments) {
        if (method.getDeclaringClass() == Object.class) {
            return switch (method.getName()) {
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> arguments != null && arguments.length == 1 && proxy == arguments[0];
                default -> "CoopMovesEmfPause";
            };
        }
        Object entity = arguments == null || arguments.length == 0 ? null : arguments[0];
        if (entity == null) return false;
        try {
            Object id = entity.getClass().getMethod("etf$getUuid").invoke(entity);
            return id instanceof UUID uuid && CoopAnimationHandler.isAnimating(uuid);
        } catch (ReflectiveOperationException exception) {
            return false;
        }
    }
}
