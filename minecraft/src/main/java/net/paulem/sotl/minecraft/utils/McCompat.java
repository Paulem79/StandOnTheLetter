package net.paulem.sotl.minecraft.utils;

import com.mojang.brigadier.arguments.ArgumentType;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.function.Predicate;

/**
 * 26.4 changed some signatures, so a direct call compiled on one side crashes on the other.
 * Methods are looked up by signature rather than by name, which differs on the obfuscated 1.21.x.
 */
public final class McCompat {
    private static final Method INPUT = factory(TagValueInput.class, ValueInput.class::equals,
            ProblemReporter.class, null, CompoundTag.class);
    private static final Method OUTPUT = factory(TagValueOutput.class, TagValueOutput.class::equals,
            ProblemReporter.class, null);
    private static final Method DIMENSION = factory(DimensionArgument.class, ArgumentType.class::isAssignableFrom);

    private McCompat() {
    }

    public static ValueInput input(HolderLookup.Provider registries, CompoundTag tag) {
        return (ValueInput) invoke(INPUT, ProblemReporter.DISCARDING, registries, tag);
    }

    public static TagValueOutput output(HolderLookup.Provider registries) {
        return (TagValueOutput) invoke(OUTPUT, ProblemReporter.DISCARDING, registries);
    }

    /** Read back with {@link DimensionArgument#getDimension}. */
    @SuppressWarnings("unchecked")
    public static ArgumentType<Object> dimension() {
        return (ArgumentType<Object>) invoke(DIMENSION);
    }

    /** {@code SoundEvents.UI_BUTTON_CLICK}, whose type changed. */
    public static Holder<SoundEvent> clickSound() {
        return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace("ui.button.click")));
    }

    /** The static method with such a result and parameters, a null parameter type matching any type. */
    private static Method factory(Class<?> owner, Predicate<Class<?>> result, Class<?>... parameters) {
        return Arrays.stream(owner.getMethods())
                .filter(method -> Modifier.isStatic(method.getModifiers()) && result.test(method.getReturnType()))
                .filter(method -> matches(method.getParameterTypes(), parameters))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No factory in " + owner.getName()));
    }

    private static boolean matches(Class<?>[] actual, Class<?>[] expected) {
        if (actual.length != expected.length) {
            return false;
        }
        for (int i = 0; i < actual.length; i++) {
            if (expected[i] != null && actual[i] != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static Object invoke(Method method, Object... arguments) {
        try {
            return method.invoke(null, arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not call " + method, e);
        }
    }
}
