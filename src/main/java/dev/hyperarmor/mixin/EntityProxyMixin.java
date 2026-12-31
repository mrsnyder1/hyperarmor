package dev.hyperarmor.mixin;

import com.radiance.client.proxy.world.EntityProxy;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Radiance's native library exports the prebuilt geometry functions, but its 1.21.4 Java code does not declare them.
 * JNI resolves natives by declaring class, so they have to live on EntityProxy itself. Skipped when Hypercar or Hyperplane already did it.
 */
@Mixin(value = EntityProxy.class, remap = false)
public abstract class EntityProxyMixin {
    @Unique
    private static native int updatePrebuiltGeometryNative(int previous, int format, int[] geometryTypes, ByteBuffer[] buffers);

    @Unique
    private static native void releasePrebuiltGeometryNative(int handle);
}
