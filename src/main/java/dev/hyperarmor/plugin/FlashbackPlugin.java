package dev.hyperarmor.plugin;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** These mixins join two other mods, so they only apply when both are there, and not when Hypercar has joined them already. */
public class FlashbackPlugin implements IMixinConfigPlugin {
    private boolean both;

    @Override
    public void onLoad(String mixinPackage) {
        both = FabricLoader.getInstance().isModLoaded("flashback") && FabricLoader.getInstance().isModLoaded("radiance")
            && FabricLoader.getInstance().getModContainer("hypercar").flatMap(m -> m.findPath("hypercar.flashback.mixins.json")).isEmpty();
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return both; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
