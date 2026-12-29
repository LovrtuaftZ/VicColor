package com.viccolor.viccolor;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.kinetic.KineticFormulaArgumentType;
import com.viccolor.viccolor.block.VicColorBlocks;
import com.viccolor.viccolor.preset.VicColorCreativeTabs;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorItems;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleShapeColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSingleColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

@Mod(VicColorMod.MOD_ID)
public final class VicColorMod {

    public static final String MOD_ID = "viccolor";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<ArgumentTypeInfo<?, ?>> COMMAND_ARGUMENT_TYPES =
            DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, MOD_ID);

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> KINETIC_FORMULA_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "kinetic_formula",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    KineticFormulaArgumentType.class,
                                    SingletonArgumentInfo.contextFree(KineticFormulaArgumentType::formula)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> SHAPE_COLOR_BUNDLE_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "shape_color_bundle",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleShapeColorBundleArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            VicParticleShapeColorBundleArgumentType::shapeBundle)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> SINGLE_COLOR_BUNDLE_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "single_color_bundle",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleSingleColorBundleArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            VicParticleSingleColorBundleArgumentType::singleBundle)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> TEXT_CONTENT_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "text_content",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleTextArgumentType.class,
                                    SingletonArgumentInfo.contextFree(VicParticleTextArgumentType::text)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> MODEL_LOCAL_VEC3_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "model_local_vec3",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    ModelLocalVec3ArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            ModelLocalVec3ArgumentType::modelLocalVec3)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> TEXT_FONT_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "text_font",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleFontArgumentType.class,
                                    SingletonArgumentInfo.contextFree(VicParticleFontArgumentType::font)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> MODEL_FILE_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "model_file",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleModelArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            VicParticleModelArgumentType::modelFile)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> POINTCLOUD_FILE_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "pointcloud_file",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticlePointcloudArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            VicParticlePointcloudArgumentType::pointcloudFile)));

    @SuppressWarnings({"unchecked", "rawtypes", "unused"})
    private static final RegistryObject<ArgumentTypeInfo<?, ?>> IMAGE_FILE_ARGUMENT =
            COMMAND_ARGUMENT_TYPES.register(
                    "image_file",
                    () ->
                            ArgumentTypeInfos.registerByClass(
                                    VicParticleImageArgumentType.class,
                                    SingletonArgumentInfo.contextFree(
                                            VicParticleImageArgumentType::imageFile)));

    public VicColorMod() {
        com.viccolor.viccolor.vfx.FxServer.register();
        var modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        COMMAND_ARGUMENT_TYPES.register(modEventBus);
        VicColorBlocks.register(modEventBus);
        VicColorItems.register(modEventBus);
        VicColorCreativeTabs.register(modEventBus);
        ParticlePresetManager.getInstance().reloadAllPresets();
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarting);
        LOGGER.info("{} (VicColor) loaded", MOD_ID);
    }

    private void onServerStarting(ServerStartingEvent event) {
        ParticlePresetManager.getInstance().reloadAllPresets();
        com.viccolor.viccolor.vicparticle.VicParticleImagePaths.ensureImagesDirectory();
        com.viccolor.viccolor.vicparticle.VicParticlePointcloudPaths.ensurePointcloudsDirectory();
    }
}
