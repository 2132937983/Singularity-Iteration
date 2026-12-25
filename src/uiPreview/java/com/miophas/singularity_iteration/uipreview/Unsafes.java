package com.miophas.singularity_iteration.uipreview;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import sun.misc.Unsafe;

/** Makes the stand-ins of the client: objects without their constructor, and their fields. Development only. */
@SuppressWarnings({"deprecation", "removal"})
final class Unsafes {
    private static final Unsafe UNSAFE = find();

    private Unsafes() {}

    private static Unsafe find() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    static <T> T allocate(Class<T> type) {
        try { return type.cast(UNSAFE.allocateInstance(type)); } catch (InstantiationException e) { throw new IllegalStateException(e); }
    }

    static Field field(Class<?> type, String name) {
        for (Class<?> at = type; at != null; at = at.getSuperclass()) {
            for (Field field : at.getDeclaredFields()) if (field.getName().equals(name)) return field;
        }
        throw new IllegalArgumentException(type.getName() + " has no field " + name);
    }

    /** Sets a field, also a final one. */
    static void put(Object target, String name, Object value) { write(field(target.getClass(), name), target, value); }

    static void putStatic(Class<?> type, String name, Object value) { write(field(type, name), null, value); }

    private static void write(Field field, Object target, Object value) {
        boolean fixed = Modifier.isStatic(field.getModifiers());
        Object base = fixed ? UNSAFE.staticFieldBase(field) : target;
        long at = fixed ? UNSAFE.staticFieldOffset(field) : UNSAFE.objectFieldOffset(field);
        Class<?> type = field.getType();
        if (type == int.class) UNSAFE.putInt(base, at, ((Number) value).intValue());
        else if (type == long.class) UNSAFE.putLong(base, at, ((Number) value).longValue());
        else if (type == double.class) UNSAFE.putDouble(base, at, ((Number) value).doubleValue());
        else if (type == float.class) UNSAFE.putFloat(base, at, ((Number) value).floatValue());
        else if (type == boolean.class) UNSAFE.putBoolean(base, at, (Boolean) value);
        else UNSAFE.putObject(base, at, value);
    }

    static <T> T get(Object target, String name) { return get(target, target instanceof Class<?> c ? c : target.getClass(), name); }

    /** The field as {@code from} (or a class above it) declares it. */
    @SuppressWarnings("unchecked")
    static <T> T get(Object target, Class<?> from, String name) {
        try {
            Field field = field(from, name);
            field.setAccessible(true);
            return (T) field.get(target instanceof Class<?> ? null : target);
        } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }
}
