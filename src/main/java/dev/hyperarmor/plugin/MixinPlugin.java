package dev.hyperarmor.plugin;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** The Radiance hooks apply only with Radiance, and the native declarations only once among the sister mods. */
public class MixinPlugin implements IMixinConfigPlugin {
    private static boolean has(String mod) { return FabricLoader.getInstance().isModLoaded(mod); }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.endsWith("EntityProxyMixin")) return has("radiance") && !has("hypercar") && !has("hyperplane");
        return !(mixin.endsWith("EntityProxyCollectMixin") || mixin.endsWith("OpenGLUiBridgeMixin") || mixin.endsWith(".WindowMixin")) || has("radiance");
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
